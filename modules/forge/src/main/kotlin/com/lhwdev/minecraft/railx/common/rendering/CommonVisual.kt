package com.lhwdev.minecraft.railx.common.rendering

import dev.engine_room.flywheel.api.instance.InstancerProvider
import dev.engine_room.flywheel.api.visual.Visual
import dev.engine_room.flywheel.api.visualization.VisualizationContext
import net.minecraft.core.Vec3i


abstract class CommonVisual(context: VisualizationContext) : Visual {
	protected val instancerProvider: InstancerProvider = context.instancerProvider()
	
	protected val renderOrigin: Vec3i = context.renderOrigin()
	
	
	override fun update(partialTick: Float) {
		updateFull()
	}
	
	protected open fun updateFull() {
		recreate()
		updateState()
	}
	
	protected open fun create() {}
	
	protected open fun recreate() {
		delete()
		create()
	}
	
	protected abstract fun updateState()
}
