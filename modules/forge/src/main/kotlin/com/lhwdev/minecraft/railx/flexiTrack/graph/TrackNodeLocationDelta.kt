package com.lhwdev.minecraft.railx.flexiTrack.graph


import com.simibubi.create.content.trains.graph.TrackNodeLocation
import net.minecraft.nbt.ByteArrayTag
import net.minecraft.nbt.Tag
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import kotlin.math.roundToInt


/**
 * Fractional position delta for [TrackNodeLocation], in precision of 1/128 blocks.
 * Canonical offsets are restricted to `x, z in -32..31` and `y in 0..127` so each
 * position maps to a unique `base + delta`, contributing `(-0.25..<0.25, 0.0..<1.0, -0.25..<0.25)`.
 *
 * - To create new delta use [Relative.from], which quantizes `Vec3` into 1/128 precision.
 * - [TrackNodeLocation.yOffsetPixels], if non-zero, overrides [y].
 */
internal open class TrackNodeLocationDelta private constructor(
	base: TrackNodeLocation,
	val x: Int,
	val y: Int,
	val z: Int,
) {
	val geometry = Vec3(
		base.x * 0.5 + x.toDouble() / Scale,
		base.y * 0.5 + y.toDouble() / Scale,
		base.z * 0.5 + z.toDouble() / Scale,
	)
	private var pixelLocation: Vec3 = EmptyPixelCache
	
	
	/**
	 * Resolves actual location from `base.y` and `base.yOffsetPixels`.
	 *
	 * Non-zero [yOffsetPixels] overrides [y].
	 */
	fun resolve(baseY: Int, yOffsetPixels: Int): Vec3 {
		if(yOffsetPixels == 0) return geometry
		
		val height = baseY * 0.5 + yOffsetPixels.toDouble() / 16.0
		val cached = pixelLocation
		if(cached.y == height) return cached
		
		val result = if(height == geometry.y) {
			// Note: both geometry and height uses mul/div by 2^n, which is guaranteed to be precise by IEEE 754.
			geometry
		} else {
			Vec3(geometry.x, height, geometry.z)
		}
		pixelLocation = result
		return result
	}
	
	fun write(yOffsetPixels: Int): Tag {
		val override = yOffsetPixels != 0 && yOffsetPixels.toLong() * PixelToScale != y.toLong()
		
		val array = ByteArray(if(override) 4 else 3)
		array[0] = (x + Bias).toByte()
		array[1] = y.toByte()
		array[2] = (z + Bias).toByte()
		// if(override) array[3] = no-op
		return ByteArrayTag(array)
	}
	
	companion object {
		private const val Scale = 128 // $Scale steps = 1 block
		private const val HalfScale = Scale / 2
		private const val HMin = -HalfScale / 2
		private const val HMax = HalfScale / 2 - 1
		private const val PixelToScale = Scale / 16
		
		private val EmptyPixelCache = Vec3(Double.NaN, Double.NaN, Double.NaN)
		
		private const val Bias = 63 // serialization compatibility
		private val NoDelta = byteArrayOf(Bias.toByte(), 0, Bias.toByte())
		
		const val YBias = 1.0 / 64 / Scale // As y is floored, add this to prevent fp error
		
		private fun create(base: TrackNodeLocation, x: Int, y: Int, z: Int): TrackNodeLocationDelta? {
			if(x == 0 && y == 0 && z == 0) return null
			return TrackNodeLocationDelta(base, x, y, z)
		}
		
		private fun resolveAbsoluteHeight(delta: TrackNodeLocationDelta?, baseY: Int, pixels: Int): Long {
			val offset = if(pixels == 0 && delta != null) delta.y.toLong() else pixels.toLong() * PixelToScale
			return baseY.toLong() * HalfScale + offset
		}
		
		@JvmStatic
		fun getNodeY(delta: TrackNodeLocationDelta?, baseY: Int, pixels: Int): Long =
			resolveAbsoluteHeight(delta, baseY, pixels).floorDiv(Scale) * 2
		
		/**
		 * Fractional part shared by equality and hashing. The low four bits preserve Create's
		 * pixel keys. Three subpixel bits and two signed six-bit offsets distinguish finer nodes.
		 */
		@JvmStatic
		fun getFraction(delta: TrackNodeLocationDelta?, baseY: Int, pixels: Int): Int {
			if(delta == null && baseY and 1 == 0) return pixels and 0b1111
			
			val y = resolveAbsoluteHeight(delta, baseY, pixels).toInt() and (Scale - 1)
			val x = delta?.x ?: 0
			val z = delta?.z ?: 0
			return (y shr 3) or ((y and 0b111) shl 4) or ((x and 0b111111) shl 7) or ((z and 0b111111) shl 13)
		}
		
		/**
		 * Note: this might mutate `base.yOffsetPixels`. This is done to convert older format to newer format in
		 * specific cases.
		 */
		@JvmStatic
		fun readAndMutate(base: TrackNodeLocation, tag: Tag?): Relative? {
			val bytes = (tag as? ByteArrayTag)?.asByteArray ?: return null
			if(bytes.size !in 3..4) return null
			
			val rx = bytes[0].toUByte().toInt() - Bias
			val ry = bytes[1].toUByte().toInt()
			val rz = bytes[2].toUByte().toInt() - Bias
			if(rx == 0 && ry == 0 && rz == 0) return null
			
			// In older format (3 bytes), delta always overrides yOffsetPixels.
			val expectsOverride = base.yOffsetPixels.toLong() * PixelToScale != ry.toLong()
			val override = bytes.size == 4
			if(expectsOverride && !override) {
				base.yOffsetPixels = 0
			}
			
			return MaybeRelative(base, rx, ry, rz)
		}
		
		@JvmStatic
		fun send(buffer: FriendlyByteBuf, delta: TrackNodeLocationDelta?) {
			if(delta == null) {
				buffer.writeBytes(NoDelta)
				return
			}
			buffer.writeByte((delta.x + Bias).toByte())
			buffer.writeByte(delta.y.toByte())
			buffer.writeByte((delta.z + Bias).toByte())
		}
		
		@JvmStatic
		fun receive(base: TrackNodeLocation, buffer: FriendlyByteBuf): TrackNodeLocationDelta? {
			val x = buffer.readByte().toUByte().toInt() - Bias
			val y = buffer.readByte().toUByte().toInt()
			val z = buffer.readByte().toUByte().toInt() - Bias
			
			require(x in HMin..HMax && y in 0..<Scale && z in HMin..HMax) {
				"Non-canonical TrackNodeLocationDelta received: ($x, $y, $z)"
			}
			return create(base, x, y, z)
		}
	}
	
	
	interface Relative {
		companion object {
			@JvmStatic
			fun from(base: TrackNodeLocation, x: Double, y: Double, z: Double): Relative? {
				val dx = ((x * 2 - base.x) * HalfScale).roundToInt()
				val dy = Mth.floor((y - base.y * 0.5) * Scale)
				val dz = ((z * 2 - base.z) * HalfScale).roundToInt()
				
				if(dx == 0 && dy == 0 && dz == 0 && !base.oddY) return null
				return MaybeRelative(base, dx, dy, dz)
			}
		}
		
		val shiftX: Int
		val shiftY: Int
		val shiftZ: Int
		
		fun withY(base: TrackNodeLocation, newY: Int): Relative
		
		fun canonicalize(base: TrackNodeLocation): TrackNodeLocationDelta?
	}
	
	private class MaybeRelative(base: TrackNodeLocation, x: Int, y: Int, z: Int) :
		TrackNodeLocationDelta(base, x, y = if(base.oddY) y + HalfScale else y, z), Relative {
		override val shiftX: Int
			get() = (x + HalfScale / 2).floorDiv(HalfScale)
		
		val shiftYBlocks: Int
			get() = y.floorDiv(Scale)
		
		override val shiftY: Int = shiftYBlocks.let { blocks ->
			if(base.oddY) 2 * blocks - 1 else 2 * blocks
		}
		
		override val shiftZ: Int
			get() = (z + HalfScale / 2).floorDiv(HalfScale)
		
		
		override fun withY(base: TrackNodeLocation, newY: Int): Relative =
			MaybeRelative(base, x, newY, z)
		
		override fun canonicalize(base: TrackNodeLocation): TrackNodeLocationDelta? {
			if(x == 0 && y == 0 && z == 0) return null
			
			val shiftX = shiftX
			val shiftY = shiftY
			val shiftZ = shiftZ
			
			if(shiftX == 0 && shiftY == 0 && shiftZ == 0)
				return this
			
			val dx = x - shiftX * HalfScale
			val dy = y - shiftYBlocks * Scale
			val dz = z - shiftZ * HalfScale
			return create(base, dx, dy, dz)
		}
	}
}


private val TrackNodeLocation.oddY: Boolean
	get() = y and 1 != 0
