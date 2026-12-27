package com.lhwdev.minecraft.railx.common.fakeTracks

import com.lhwdev.minecraft.railx.RailXConfig
import com.lhwdev.minecraft.railx.common.primaryPositions
import com.lhwdev.minecraft.railx.middleTrack.MiddleTrackBlockEntity
import com.lhwdev.minecraft.railx.middleTrack.matchesMiddleCurve
import com.lhwdev.minecraft.railx.registry.AllBlocks
import com.lhwdev.minecraft.railx.utils.math.CreateBezier3dWithNormal
import com.simibubi.create.content.trains.track.BezierConnection
import com.simibubi.create.content.trains.track.FakeTrackBlock
import com.simibubi.create.foundation.block.ProperWaterloggedBlock
import it.unimi.dsi.fastutil.longs.Long2LongLinkedOpenHashMap
import it.unimi.dsi.fastutil.longs.LongArrayList
import net.minecraft.core.BlockPos
import net.minecraft.core.Vec3i
import net.minecraft.util.Mth
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.Vec3
import org.joml.Vector3d
import java.util.*
import kotlin.math.abs
import com.simibubi.create.AllBlocks as CreateBlocks


abstract class FakeTrackState {
	abstract val blocksCount: Int
	
	abstract fun isInvalid(): Boolean
	
	abstract fun isAllChunksLoaded(level: Level): Boolean
	
	abstract fun placeFakeTracks(level: Level, blocksRange: IntRange, remove: Boolean, loadedOnly: Boolean = false)
	
	fun placeAllFakeTracks(level: Level, remove: Boolean, loadedOnly: Boolean = false) {
		placeFakeTracks(level, blocksRange = 0 until blocksCount, remove, loadedOnly)
	}
	
	
	object Empty : FakeTrackState() {
		override val blocksCount: Int
			get() = 0
		
		override fun isInvalid(): Boolean =
			RailXConfig.Server.common.noFakeTracks.isFalse || shouldPlaceMiddleTracks
		
		override fun isAllChunksLoaded(level: Level): Boolean =
			true
		
		override fun placeFakeTracks(level: Level, blocksRange: IntRange, remove: Boolean, loadedOnly: Boolean) {}
	}
}


private const val MiddlePlacementBaseGap = 16


internal val shouldPlaceMiddleTracks: Boolean
	get() = RailXConfig.Server.middleTrack.enabled.isTrue && RailXConfig.Server.middleTrack.enablePlacing.isTrue


abstract class FakeTrackStateBase(val curve: BezierConnection) : FakeTrackState() {
	protected val placeFakeTracks = RailXConfig.Server.common.noFakeTracks.isFalse
	protected val placeMiddle = shouldPlaceMiddleTracks
	protected val placeGap = RailXConfig.Server.middleTrack.placeGap.asInt
	
	override val blocksCount: Int
		get() = blocks.size
	
	override fun isInvalid(): Boolean =
		RailXConfig.Server.common.noFakeTracks.isFalse != placeFakeTracks ||
			shouldPlaceMiddleTracks != placeMiddle ||
			(placeMiddle && RailXConfig.Server.middleTrack.placeGap.asInt != placeGap)
	
	override fun isAllChunksLoaded(level: Level): Boolean {
		var previousChunk = Long.MIN_VALUE
		for(index in blocks.indices) {
			val pos = blocks.getLong(index)
			val chunkX = BlockPos.getX(pos) shr 4
			val chunkZ = BlockPos.getZ(pos) shr 4
			val chunk = ChunkPos.asLong(chunkX, chunkZ)
			
			if(chunk == previousChunk) continue
			if(!level.hasChunk(chunkX, chunkZ)) return false
			previousChunk = chunk
		}
		return true
	}
	
	protected abstract val blocks: LongArrayList
	
	protected abstract fun placesMiddleAt(index: Int): Boolean
	
	override fun placeFakeTracks(level: Level, blocksRange: IntRange, remove: Boolean, loadedOnly: Boolean) {
		val pos = BlockPos.MutableBlockPos()
		val removePrevious = remove && RailXConfig.Server.middleTrack.removePrevious.isTrue
		for(index in blocksRange) {
			pos.set(blocks.getLong(index))
			if(loadedOnly && !level.hasChunk(pos.x shr 4, pos.z shr 4)) continue
			
			val state = level.getBlockState(pos)
			if(remove) {
				removeFakeTrack(level, pos, state, removePrevious)
			} else {
				placeFakeTrack(level, pos, state, placeMiddle = placesMiddleAt(index))
			}
		}
	}
	
	private fun placeFakeTrack(level: Level, pos: BlockPos, state: BlockState, placeMiddle: Boolean) {
		val fluid = state.fluidState
		if(!fluid.isEmpty && !fluid.isSourceOfType(Fluids.WATER)) return
		
		if(placeMiddle) {
			if(AllBlocks.MiddleTrack.has(state)) {
				val middle = level.getBlockEntity(pos) as? MiddleTrackBlockEntity
				if(middle != null) {
					val existingIndex = middle.connections.indexOfFirst { it.bePositions == curve.bePositions }
					if(existingIndex == -1) {
						middle.updateConnections(middle.connections.plus<BezierConnection>(curve))
					} else if(!middle.connections[existingIndex].matchesMiddleCurve(curve)) {
						val updated = middle.connections.toMutableList()
						updated[existingIndex] = curve
						middle.updateConnections(updated)
					}
					FakeTrackBlock.keepAlive(level, pos)
					return
				}
			}
			if(state.canBeReplaced()) {
				val newState = ProperWaterloggedBlock.withWater(level, AllBlocks.MiddleTrack.defaultState, pos)
				level.setBlock(pos, newState, Block.UPDATE_ALL)
				(level.getBlockEntity(pos) as? MiddleTrackBlockEntity)?.updateConnections(listOf(curve))
			}
		} else {
			if(AllBlocks.MiddleTrack.has(state)) return
			if(!CreateBlocks.FAKE_TRACK.has(state) && state.canBeReplaced()) {
				val newState = ProperWaterloggedBlock.withWater(level, CreateBlocks.FAKE_TRACK.defaultState, pos)
				level.setBlock(pos, newState, Block.UPDATE_ALL)
			}
		}
		
		FakeTrackBlock.keepAlive(level, pos)
	}
	
	private fun removeFakeTrack(level: Level, pos: BlockPos, state: BlockState, removePrevious: Boolean) {
		if(CreateBlocks.FAKE_TRACK.has(state)) {
			level.removeBlock(pos, false)
		} else if(AllBlocks.MiddleTrack.has(state)) {
			val middle = level.getBlockEntity(pos) as? MiddleTrackBlockEntity
			if(removePrevious || middle == null) {
				level.removeBlock(pos, false)
				return
			}
			
			val positions = curve.primaryPositions
			val previous = middle.connections.indexOfFirst { it.bePositions == positions }
			if(previous != -1) {
				val connections = middle.connections.toMutableList()
				connections.removeAt(previous)
				
				if(connections.isEmpty()) {
					level.removeBlock(pos, false)
				} else {
					middle.updateConnections(connections)
				}
			}
		}
	}
}

class MiddleOnlyFakeTrackState(curve: BezierConnection) : FakeTrackStateBase(curve) {
	override val blocks: LongArrayList =
		curve.rasterizeMiddlesOrdered(offset = curve.bePositions.first.above(), placeGap)
	
	override fun placesMiddleAt(index: Int): Boolean = true
}

class FakeTrackStateImpl(curve: BezierConnection) : FakeTrackStateBase(curve) {
	override val blocks: LongArrayList = curve.rasterizeOrdered(offset = curve.bePositions.first.above())
	
	private val middleIndices = BitSet().also { indices ->
		if(!placeMiddle || blocks.isEmpty) return@also
		
		var chunkX = BlockPos.getX(blocks.getLong(0)) shr 4
		var chunkZ = BlockPos.getZ(blocks.getLong(0)) shr 4
		for(index in MiddlePlacementBaseGap until blocks.size step MiddlePlacementBaseGap) {
			val pos = blocks.getLong(index)
			val newChunkX = BlockPos.getX(pos) shr 4
			val newChunkZ = BlockPos.getZ(pos) shr 4
			if(abs(newChunkX - chunkX) >= placeGap || abs(newChunkZ - chunkZ) >= placeGap) {
				indices.set(index)
				chunkX = newChunkX
				chunkZ = newChunkZ
			}
		}
	}
	
	override fun placesMiddleAt(index: Int): Boolean =
		middleIndices[index]
}


private fun BezierConnection.rasterizeMiddlesOrdered(offset: Vec3i, placeGap: Int): LongArrayList {
	val result = LongArrayList()
	var chunkX = 0
	var chunkZ = 0
	forEachRasterPosition(offset, step = MiddlePlacementBaseGap) { index, pos ->
		val newChunkX = BlockPos.getX(pos) shr 4
		val newChunkZ = BlockPos.getZ(pos) shr 4
		if(index == 0) {
			chunkX = newChunkX
			chunkZ = newChunkZ
		} else if(abs(newChunkX - chunkX) >= placeGap || abs(newChunkZ - chunkZ) >= placeGap) {
			result.add(pos)
			chunkX = newChunkX
			chunkZ = newChunkZ
		}
	}
	return result
}


fun BezierConnection.rasterizeOrdered(offset: Vec3i): LongArrayList {
	val blocks = Long2LongLinkedOpenHashMap()
	val origin = bePositions.first
	val center = starts.first.add(starts.second).scale(0.5)
		.add((offset.x - origin.x).toDouble(), 0.0, (offset.z - origin.z).toDouble())
	
	var prev = 0L
	var prev2 = 0L
	var prev3 = 0L
	forEachRasterPosition(offset, step = 1) { _, pos ->
		val column = BlockPos.asLong(BlockPos.getX(pos), 0, BlockPos.getZ(pos))
		val sizeBefore = blocks.size
		val previous = blocks.putIfAbsent(column, pos)
		if(blocks.size == sizeBefore) {
			if(BlockPos.getY(pos) < BlockPos.getY(previous)) blocks.put(column, pos)
			return@forEachRasterPosition
		}
		
		if(sizeBefore >= 3 && isLineDoubled(prev3, prev2, prev)) {
			val removePrev = isLineDoubled(prev2, prev, column) && diff(prev, center) > diff(prev2, center)
			if(removePrev) {
				blocks.remove(prev)
			} else {
				blocks.remove(prev2)
				prev2 = prev
			}
		} else {
			prev3 = prev2
			prev2 = prev
		}
		prev = column
	}
	return LongArrayList(blocks.values)
}


private inline fun BezierConnection.forEachRasterPosition(offset: Vec3i, step: Int, visit: (Int, Long) -> Unit) {
	val bezier = CreateBezier3dWithNormal(this)
	
	val segmentCount = segmentCount
	val lut = stepLUT
	
	val faceNormal = Vector3d()
	val hNormal = Vector3d()
	
	val point = Vector3d()
	val inner = Vector3d()
	for(index in 0 until segmentCount step step) {
		val t = ((index + 0.5f) * lut[index] / segmentCount)
			.toDouble()
			.coerceIn(0.0, 1.0)
		
		bezier.positionTo(t, dest = point)
		bezier.faceNormalTo(t, dest = faceNormal)
		
		bezier.hNormalTo(t, faceNormal, dest = hNormal)
			.mul(.05f.toDouble())
		
		point.add(faceNormal.mul(-.25))
		
		// rail1 = point + hNormal, rail2 = point - hNormal, point = (rail1 + rail2) / 2
		inner.set(point).add(hNormal)
		point.sub(hNormal)
		inner.add(point, point).mul(.5)
		
		val pos = BlockPos.asLong(
			Mth.floor(point.x) + offset.x,
			Mth.floor(point.y) + offset.y,
			Mth.floor(point.z) + offset.z,
		)
		visit(index, pos)
	}
}


private fun diff(from: Long, to: Vec3): Double {
	return to.distanceToSqr(BlockPos.getX(from) + 0.5, to.y, BlockPos.getZ(from) + 0.5)
}

private fun isLineDoubled(from: Long, via: Long, to: Long): Boolean {
	val diff1x = BlockPos.getX(via) - BlockPos.getX(from)
	val diff1z = BlockPos.getZ(via) - BlockPos.getZ(from)
	val diff2x = BlockPos.getX(to) - BlockPos.getX(via)
	val diff2z = BlockPos.getZ(to) - BlockPos.getZ(via)
	return abs(diff1x) + abs(diff1z) == 1 && abs(diff2x) + abs(diff2z) == 1 && diff1x != diff2x && diff1z != diff2z
}
