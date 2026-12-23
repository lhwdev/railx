package com.lhwdev.minecraft.railx.mixin.compat.loconautics.carriageTilt;


import com.lhwdev.minecraft.railx.compat.loconautics.ScheduleCurveCant;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.lycoris.loconautics.content.schedule.ScheduleCurveSpeed;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.TrackEdge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;


/**
 * Might break mixin chain when enabled by config. (`RailXConfig.Server.compat.loconauticsCantScheduleSpeed`)
 * <p>
 * - 'break mixin chain' meant silently discarding original.
 */
@Mixin(value = ScheduleCurveSpeed.class, remap = false)
public class ScheduleCurveSpeedMixin {
	@WrapOperation(method = "lambda$refresh$2", at = @At(value = "INVOKE", target = "Lcom/lycoris/loconautics" +
		"/content/schedule/ScheduleCurveSpeed;curvatureOf(Lcom/simibubi/create/content/trains/graph/TrackEdge;)D"),
		require = 0)
	private static double curvatureForRefresh(
		TrackEdge edge,
		Operation<Double> original,
		@Share("cantEdge") LocalRef<TrackEdge> cantEdge
	) {
		if(!ScheduleCurveCant.isEnabled()) return original.call(edge);
		cantEdge.set(edge);
		return 0.0;
	}
	
	@WrapOperation(method = "onCurveCap", at = @At(value = "INVOKE", target = "Lcom/lycoris/loconautics/content" +
		"/schedule/ScheduleCurveSpeed;curvatureOf(Lcom/simibubi/create/content/trains/entity/TravellingPoint;)D"),
		require = 0)
	private static double curvatureForPoint(
		TravellingPoint point,
		Operation<Double> original,
		@Share("cantEdge") LocalRef<TrackEdge> cantEdge
	) {
		if(!ScheduleCurveCant.isEnabled()) return original.call(point);
		cantEdge.set(point == null ? null : point.edge);
		return 0.0;
	}
	
	@WrapOperation(method = {"lambda$refresh$2", "onCurveCap"}, at = @At(value = "INVOKE", target = "Lcom/lycoris" +
		"/loconautics/content/schedule/ScheduleCurveSpeed;capFor" +
		"(Lcom/lycoris/loconautics/content/schedule/ScheduleCurveSpeed$Plan;D)D"), require = 0)
	private static double capForEdge(
		@Coerce Object plan,
		double curvature,
		Operation<Double> original,
		@Share("cantEdge") LocalRef<TrackEdge> cantEdge
	) {
		var edge = cantEdge.get();
		if(edge == null) return original.call(plan, curvature);
		
		cantEdge.set(null);
		return railx$capFor(plan, edge, original);
	}
	
	@Unique
	private static double railx$capFor(Object plan, TrackEdge edge, Operation<Double> original) {
		var curve = ScheduleCurveCant.getCurve(edge);
		double curvature = curve == null ? 0.0 : curve.getSharpestCurvature();
		double cap = original.call(plan, curvature);
		if(curve == null || curvature <= 0 || !Double.isFinite(cap)) return cap;
		
		double gravity = ((ScheduleCurveSpeedPlanAccessor) plan).railx$getGravityMagnitude(); // gN
		return curve.calculateSpeedCap(edge, cap, gravity);
	}
}
