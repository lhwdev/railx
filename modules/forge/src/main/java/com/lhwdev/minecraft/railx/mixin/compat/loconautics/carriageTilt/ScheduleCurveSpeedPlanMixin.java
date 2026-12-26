package com.lhwdev.minecraft.railx.mixin.compat.loconautics.carriageTilt;


import com.lhwdev.minecraft.railx.compat.loconautics.ScheduleCurveCant;
import com.lycoris.loconautics.trainphysics.glue.CarriageRoll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;


@Mixin(targets = "com.lycoris.loconautics.content.schedule.ScheduleCurveSpeed$Plan", remap = false)
public abstract class ScheduleCurveSpeedPlanMixin implements ScheduleCurveCant.Plan {
	@Shadow List<? /* Rated */> cars;
	@Shadow double gN;
	
	@Unique private List<?> railx$ratedCars;
	@Unique private double railx$ratedGravity;
	@Unique private double railx$gravityRatio;
	
	@Override
	public double railx$getGravityRatio() {
		if(cars == railx$ratedCars && gN == railx$ratedGravity) return railx$gravityRatio;
		
		double speed = Double.POSITIVE_INFINITY;
		for(Object car : cars) {
			var roll = ((ScheduleCurveSpeedRatedAccessor) car).getRoll();
			speed = Math.min(speed, CarriageRoll.safeCurveSpeed(roll, gN, 1.0, 0.5));
		}
		
		railx$ratedCars = cars;
		railx$ratedGravity = gN;
		railx$gravityRatio = speed > 0.0 ? gN / (speed * speed) : 0.0;
		return railx$gravityRatio;
	}
}
