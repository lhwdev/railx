package com.lhwdev.minecraft.railx.mixin.compat.loconautics.carriageTilt;


import com.lhwdev.minecraft.railx.compat.loconautics.ScheduleCurveCant;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.lycoris.loconautics.content.schedule.ScheduleCurveSpeed;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.TrackEdge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;


@Mixin(value = ScheduleCurveSpeed.class, remap = false)
public class ScheduleCurveSpeedMixin {
	@WrapOperation(method = "lambda$refresh$2", at = @At(value = "INVOKE", target = "Lcom/lycoris/loconautics" +
		"/content/schedule/ScheduleCurveSpeed;curvatureOf(Lcom/simibubi/create/content/trains/graph/TrackEdge;)D"),
		require = 0)
	private static double curvatureForRefresh(
		TrackEdge edge,
		Operation<Double> original,
		@Local(argsOnly = true, index = 0) @Coerce Object plan
	) {
		double curvature = original.call(edge);
		return ScheduleCurveCant.effectiveCurvature(edge, curvature, (ScheduleCurveCant.Plan) plan);
	}
	
	@WrapOperation(method = "onCurveCap", at = @At(value = "INVOKE", target = "Lcom/lycoris/loconautics/content" +
		"/schedule/ScheduleCurveSpeed;curvatureOf(Lcom/simibubi/create/content/trains/entity/TravellingPoint;)D"),
		require = 0)
	private static double curvatureForPoint(
		TravellingPoint point,
		Operation<Double> original,
		@Local(argsOnly = true, index = 0) @Coerce Object plan
	) {
		double curvature = original.call(point);
		if(point == null) return curvature;
		return ScheduleCurveCant.effectiveCurvature(point.edge, curvature, (ScheduleCurveCant.Plan) plan);
	}
}
