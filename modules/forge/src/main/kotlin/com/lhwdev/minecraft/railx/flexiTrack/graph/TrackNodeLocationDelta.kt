package com.lhwdev.minecraft.railx.flexiTrack.graph

import com.lhwdev.minecraft.railx.utils.math.similarTo
import com.simibubi.create.content.trains.graph.TrackNodeLocation
import net.minecraft.nbt.ByteArrayTag
import net.minecraft.nbt.Tag
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * Stores a quantized fractional offset of [TrackNodeLocation], with maximum influence of
 * `[-0.25..<0.25, 0..<1, -0.25..<0.25]`.
 *
 * The base node has precision of `[1/2, 1, 1/2]`, with [TrackNodeLocation.yOffsetPixels] having `1/16` precision, thus
 * final precision of `[1/2, 1/16, 1/2]`.
 * When combined with [TrackNodeLocationDelta], it will have precision
 * of `[1/128, 1/128, 1/128]`.
 *
 * ## Internal Format
 *
 * The mixin stores canonical offsets in `[-32..31, 0..127, -32..31]`. New X/Z offsets are initially
 * clamped to `-32..32` so the mixin can carry `+32` into the base without losing precision.
 * Decoding accepts the wider legacy offsets before the mixin normalizes them.
 *
 * The problem is that [y] conflicts with [TrackNodeLocation.yOffsetPixels]. In use cases, only `y` or `yOffsetPixels`
 * will be nonzero. When constructing [TrackNodeLocation] with i.e. `(0.5, 0.75, 2.0)`, it will have `yOffsetPixels`
 * rather than `delta.y`, while either x, y, z could be coerced to be more precise than `[1/2, 1/16, 1/2]`, it will
 * have `yOffsetPixels = 0`.
 *
 * Additional note for design:
 * One possible design could make y as delta to `yOffsetPixels`, so final `location.y` would be
 * `location.y + location.yOffsetPixels / 16.0 + delta.y / 128.0`. The problem with this is that `yOffsetPixels` is
 * changed by Create for smooth placement, so if flexible track itself has gradient, its node location might be replaced.
 *
 * @see com.lhwdev.minecraft.railx.mixin.flexiTrack.graph.TrackNodeLocationMixin
 */
open class TrackNodeLocationDelta private constructor(
	base: TrackNodeLocation,
	@JvmField val x: Int,
	@JvmField val y: Int,
	@JvmField val z: Int,
) {
	val location: Vec3 = Vec3(
		(base.x + x.toDouble() / HScale) * 0.5,
		base.y * 0.5 + y / VScale.toDouble(),
		(base.z + z.toDouble() / HScale) * 0.5,
	)
	
	
	/** returns -1 if this cannot be replaced with `yOffset`. */
	fun asYOffset(): Int {
		if(x != 0 || z != 0) return -1
		if(y % VScaleToYOffset != 0) return -1
		return y / VScaleToYOffset
	}
	
	
	fun rebaseToDelta(base: TrackNodeLocation, shiftX: Int, shiftZ: Int): TrackNodeLocationDelta? {
		val newX = x - shiftX * HScale
		val newZ = z - shiftZ * HScale
		return create(base, newX, y, newZ)?.asDelta(base)
	}
	
	/**
	 * Coerces this instance, converting 'implicit relative mode' into canonical. It's your responsibility to fit
	 * x, y, z inside boundary.
	 * - [of] truncates to coerce in range.
	 * - [ofRelative] does not truncate. `ofRelative(...).asDelta()` would yield similar result to `of`.
	 * - [rebaseToDelta] converts relative into canonical, shifting by input. Just see
	 *   [com.lhwdev.minecraft.railx.mixin.flexiTrack.graph.TrackNodeLocationMixin].
	 */
	fun asDelta(base: TrackNodeLocation): TrackNodeLocationDelta? {
		// check(x in HMin..HMax) { "x !in range: $x" }
		// check(y in 0..VMax) { "y !in range: $y" }
		// check(z in HMin..HMax) { "z !in range: $z" }
		if(x !in HMin..HMax || y !in 0..VMax || z !in HMin..HMax) {
			return create(
				base,
				x = x.coerceIn(HMin, HMax),
				y = y.coerceIn(0, VMax),
				z = z.coerceIn(HMin, HMax),
			)
		}
		
		return this
	}
	
	
	fun write(): Tag = byteArrayOf(
		(x + HBase).toByte(),
		y.toByte(),
		(z + HBase).toByte()
	).let { ByteArrayTag(it) }
	
	fun send(buffer: FriendlyByteBuf) {
		buffer.writeByte((x + HBase).toByte())
		buffer.writeByte(y.toByte())
		buffer.writeByte((z + HBase).toByte())
	}
	
	
	override fun hashCode(): Int = (x * 31 + y) * 31 + z
	
	override fun equals(other: Any?): Boolean = when {
		this === other -> true
		other !is TrackNodeLocationDelta -> false
		else -> x == other.x && y == other.y && z == other.z
	}
	
	
	companion object {
		const val HBase = 63
		const val HScale = 64
		const val HMin = -32
		const val HMax = 31
		
		const val VScale = 128
		const val VMax = 127
		
		private const val VScaleToYOffset = VScale / 16
		
		
		@JvmStatic
		fun of(base: TrackNodeLocation, vec: Vec3): TrackNodeLocationDelta? =
			of(base, vec.x, vec.y, vec.z)
		
		@JvmStatic
		fun of(base: TrackNodeLocation, x: Double, y: Double, z: Double): TrackNodeLocationDelta? {
			if(isIntTrackNodeLocation(x, y, z)) return null
			
			val dx = ((x * 2.0 - base.x) * HScale).roundToInt().coerceIn(HMin, HMax)
			val dy = Mth.floor((y - base.y * 0.5) * VScale).coerceIn(0, VMax)
			val dz = ((z * 2.0 - base.z) * HScale).roundToInt().coerceIn(HMin, HMax)
			return create(base, dx, dy, dz)
		}
		
		@JvmStatic
		fun ofRelative(base: TrackNodeLocation, vec: Vec3): TrackNodeLocationDelta? =
			ofRelative(base, vec.x, vec.y, vec.z)
		
		@JvmStatic
		fun ofRelative(base: TrackNodeLocation, x: Double, y: Double, z: Double): TrackNodeLocationDelta? {
			if(isIntTrackNodeLocation(x, y, z)) return null
			
			val dx = ((x * 2.0 - base.x) * HScale).roundToInt()
			val dy = Mth.floor((y - base.y * 0.5) * VScale)
			val dz = ((z * 2.0 - base.z) * HScale).roundToInt()
			return create(base, dx, dy, dz)
		}
		
		private fun create(base: TrackNodeLocation, x: Int, y: Int, z: Int): TrackNodeLocationDelta? {
			if(x == 0 && y == 0 && z == 0) return null
			return TrackNodeLocationDelta(base, x, y, z)
		}
		
		@JvmField
		val DefaultAsBytes: ByteArray = byteArrayOf(HBase.toByte(), 0, HBase.toByte())
		
		@JvmStatic
		fun read(base: TrackNodeLocation, tag: ByteArrayTag): TrackNodeLocationDelta? {
			val array = tag.asByteArray
			val x = array[0].toUByte().toInt() - HBase
			val y = array[1].toUByte().toInt()
			val z = array[2].toUByte().toInt() - HBase
			return create(base, x, y, z)
		}
		
		@JvmStatic
		fun receive(base: TrackNodeLocation, buffer: FriendlyByteBuf): TrackNodeLocationDelta? {
			val x = buffer.readByte().toUByte().toInt() - HBase
			val y = buffer.readByte().toUByte().toInt()
			val z = buffer.readByte().toUByte().toInt() - HBase
			return create(base, x, y, z)
		}
	}
}

private fun isIntTrackNodeLocation(x: Double, y: Double, z: Double): Boolean {
	val x = x * 2.0
	val z = z * 2.0
	return round(x) similarTo x &&
		floor(y) similarTo y &&
		round(z) similarTo z
}
