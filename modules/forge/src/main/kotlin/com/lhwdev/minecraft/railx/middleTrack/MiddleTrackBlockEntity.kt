package com.lhwdev.minecraft.railx.middleTrack

import com.lhwdev.minecraft.railx.RailX
import com.lhwdev.minecraft.railx.RailXConfig
import com.lhwdev.minecraft.railx.common.asPrimary
import com.lhwdev.minecraft.railx.utils.CompactBezierConnection
import com.lhwdev.minecraft.railx.utils.minecraft.getBlockEntityIfLoaded
import com.simibubi.create.content.trains.track.BezierConnection
import com.simibubi.create.content.trains.track.FakeTrackBlockEntity
import com.simibubi.create.content.trains.track.TrackBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState


class MiddleTrackBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) :
	FakeTrackBlockEntity(type, pos, state), MiddleTrackLikeBlockEntity {
	
	var connections: List<BezierConnection> = emptyList()
		private set
	
	override fun getConnectionValues(): List<BezierConnection> =
		connections
	
	private var pendingConnections: List<BezierConnection>? = null
	
	fun updateConnections(value: List<BezierConnection>) {
		check(value.all { it.primary }) { "given value is not primary" }
		val level = level
		if(level == null || level.getBlockEntity(blockPos) !== this) {
			pendingConnections = value
			return
		}
		
		val all = GlobalConnections[level].updateMiddle(this, value)
		if(all.isEmpty() && !level.isClientSide) {
			level.removeBlock(blockPos, false)
			return
		}
		
		connections = all
		notifyUpdate()
	}
	
	override fun onLoad() {
		super.onLoad()
		
		val level = level ?: return
		val pending = pendingConnections
		pendingConnections = null
		
		val current = pending ?: connections
		if(!level.isClientSide && (current.isEmpty() || RailXConfig.Server.middleTrack.removePrevious.isTrue)) {
			level.removeBlock(blockPos, false)
			return
		}
		
		if(pending != null) updateConnections(pending)
	}
	
	override fun randomTick() {
		val level = level ?: return
		if(level.isClientSide) return
		
		if(RailXConfig.Server.middleTrack.removePrevious.isTrue || connections.isEmpty()) {
			level.removeBlock(blockPos, false)
			return
		}
		
		val valid = connections.filter { curve ->
			val from = curve.bePositions.first
			val to = curve.bePositions.second
			
			fun connection(from: BlockPos, to: BlockPos) =
				(level.getBlockEntityIfLoaded(from) as? TrackBlockEntity)
					?.connections?.get(to)
					?.asPrimary()
			
			val endpoint = connection(from, to) ?: connection(to, from)
			endpoint?.matchesMiddleCurve(curve) ?: curve.isInTrackGraph(level)
		}
		if(valid.size != connections.size) {
			updateConnections(valid)
		}
	}
	
	// Be aware that this is also called on chunk unload!
	override fun setRemoved() {
		super.setRemoved()
		
		level?.let { GlobalConnections[it].removeMiddle(this) }
		connections = emptyList()
	}
	
	
	override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
		super.saveAdditional(tag, registries)
		tag.put("Connections", connections.mapTo(ListTag()) { CompactBezierConnection.write(it, blockPos) })
	}
	
	override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
		super.loadAdditional(tag, registries)
		val list = tag.getList("Connections", Tag.TAG_COMPOUND.toInt())
			.mapNotNull { t ->
				val curve = CompactBezierConnection.read(t as CompoundTag, blockPos)
				when {
					curve == null -> null
					!curve.primary -> {
						RailX.Logger.warn("Ignoring non-primary curve in MiddleTrackBlockEntity at $blockPos")
						null
					}
					
					else -> curve
				}
			}
		updateConnections(list)
	}
}


