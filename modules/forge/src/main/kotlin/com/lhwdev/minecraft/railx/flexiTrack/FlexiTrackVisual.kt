package com.lhwdev.minecraft.railx.flexiTrack

import com.lhwdev.minecraft.railx.common.rendering.CommonTrackVisual
import com.lhwdev.minecraft.utils.vectors.minus
import com.mojang.blaze3d.vertex.PoseStack
import com.simibubi.create.content.trains.track.BezierConnection
import com.simibubi.create.content.trains.track.TrackBlock
import com.simibubi.create.content.trains.track.TrackShape
import dev.engine_room.flywheel.api.instance.Instance
import dev.engine_room.flywheel.api.visual.BlockEntityVisual
import dev.engine_room.flywheel.api.visual.LightUpdatedVisual
import dev.engine_room.flywheel.api.visualization.VisualizationContext
import dev.engine_room.flywheel.lib.instance.InstanceTypes
import dev.engine_room.flywheel.lib.instance.TransformedInstance
import dev.engine_room.flywheel.lib.model.Models
import dev.engine_room.flywheel.lib.transform.TransformStack
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import it.unimi.dsi.fastutil.longs.LongSet
import net.minecraft.core.SectionPos
import net.minecraft.world.level.LightLayer
import java.util.function.Consumer


open class FlexiTrackVisual(context: VisualizationContext, val track: FlexiTrackBlockEntity) :
	CommonTrackVisual(context), BlockEntityVisual<FlexiTrackBlockEntity>, LightUpdatedVisual {
	
	@Suppress("UNUSED_PARAMETER")
	constructor(context: VisualizationContext, track: FlexiTrackBlockEntity, partialTick: Float) : this(context, track)
	
	private var blockVisual: BlockVisual? = null
	
	final override var beziers: List<Bezier> = emptyList()
	
	
	init {
		create()
	}
	
	
	override fun create() {
		blockVisual = BlockVisual()
		
		beziers = track.connections.values
			.mapNotNull { createInstance(it) }
	}
	
	open fun createInstance(curve: BezierConnection): Bezier? {
		if(!curve.isPrimary) return null
		return Bezier(curve)
	}
	
	override fun delete() {
		super.delete()
		beziers = emptyList()
		
		blockVisual?.delete()
		blockVisual = null
	}
	
	override fun updateLight(partialTick: Float) {
		blockVisual?.updateLight()
	}
	
	override fun collectLightSections(): LongSet {
		val sections = super.collectLightSections()
		val blockSection = SectionPos.asLong(track.blockPos)
		
		if(sections.isEmpty()) return LongSet.of(blockSection)
		return try {
			sections.add(blockSection)
			sections
		} catch(_: UnsupportedOperationException) {
			LongOpenHashSet(sections).also { it.add(blockSection) }
		}
	}
	
	override fun collectCrumblingInstances(to: Consumer<Instance?>) {
		blockVisual?.collectCrumblingInstances(to)
		beziers.forEach { it.collectCrumblingInstances(to) }
	}
	
	
	private inner class BlockVisual {
		private val blocks: List<TransformedInstance>
		
		init {
			val trackBlock = track.block.normalBlock
			val trackState = trackBlock.defaultBlockState()
				.setValue(TrackBlock.SHAPE, TrackShape.XO)
			
			val instancer = instancerProvider.instancer(InstanceTypes.TRANSFORMED, Models.block(trackState))
			
			val visualPos = track.blockPos - renderOrigin
			val center = track.center
			blocks = track.state.shapeCache.map { axis ->
				val block = instancer.createInstance()
				val pose = PoseStack()
				TransformStack.of(pose)
					.translate(visualPos)
					.rotateAround(axis.rotationValue, center)
				
				block.setTransform(pose)
				block.setChanged()
				block
			}
			
			updateLight()
		}
		
		fun delete() {
			blocks.forEach { it.delete() }
		}
		
		fun updateLight() {
			val level = track.level!!
			val pos = track.blockPos
			val blockLight = level.getBrightness(LightLayer.BLOCK, pos)
			val skyLight = level.getBrightness(LightLayer.SKY, pos)
			blocks.forEach { block ->
				block.light(blockLight, skyLight)
				block.setChanged()
			}
		}
		
		fun collectCrumblingInstances(to: Consumer<Instance?>) {
			blocks.forEach { to.accept(it) }
		}
	}
}
