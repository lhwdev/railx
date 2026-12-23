package com.lhwdev.minecraft.railx.mixin.compat.loconautics.carriageTilt;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;


@Mixin(targets = "com.lycoris.loconautics.content.schedule.ScheduleCurveSpeed$Plan", remap = false)
public interface ScheduleCurveSpeedPlanAccessor {
	@Accessor("gN")
	double railx$getGravityMagnitude();
}
