package com.lhwdev.minecraft.railx.mixin.compat.loconautics.carriageTilt;


import com.lycoris.loconautics.trainphysics.glue.CarriageRoll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;


@Mixin(targets = "com.lycoris.loconautics.content.schedule.ScheduleCurveSpeed$Rated", remap = false)
public interface ScheduleCurveSpeedRatedAccessor {
	@Accessor("roll")
	CarriageRoll.Roll getRoll();
}
