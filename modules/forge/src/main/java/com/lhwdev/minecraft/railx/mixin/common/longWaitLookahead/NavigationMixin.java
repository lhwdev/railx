package com.lhwdev.minecraft.railx.mixin.common.longWaitLookahead;

import com.lhwdev.minecraft.railx.RailXConfig;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.trains.entity.Navigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(value = Navigation.class, priority = 2000)
public class NavigationMixin {
	@ModifyExpressionValue(method = "tick", at = @At(value = "CONSTANT", args = "doubleValue=4.5"), require = 0)
	double modifyPreDepartureLookAhead(double original) {
		double lookaheadDistance =
			RailXConfig.Server.Value.getCommon().getAwaitDepartureForSignalDistance().getAsDouble();
		return lookaheadDistance == 0.0 ? original : lookaheadDistance;
	}
}
