package com.lhwdev.minecraft.railx.common.carriageTilt

import com.lhwdev.minecraft.railx.flexiTrack.FlexiDirection
import com.simibubi.create.content.trains.entity.Carriage
import net.createmod.catnip.data.Couple


@Suppress("PropertyName")
interface DimensionalCarriageEntityWithTilt {
	val `railx$tilt`: Couple<FlexiDirection?>
}

val Carriage.DimensionalCarriageEntity.tilt: Couple<FlexiDirection?>
	get() = (this as DimensionalCarriageEntityWithTilt).`railx$tilt`
