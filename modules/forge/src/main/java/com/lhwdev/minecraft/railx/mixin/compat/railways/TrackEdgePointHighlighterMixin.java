package com.lhwdev.minecraft.railx.mixin.compat.railways;


import com.lhwdev.minecraft.railx.compat.railways.FlexiTrackEdgePointHighlighter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.railwayteam.railways.content.coupling.coupler.SecondaryTrackTargetingBehaviour;
import com.railwayteam.railways.content.qol.TrackEdgePointHighlighter;
import com.simibubi.create.content.trains.graph.TrackGraphLocation;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import net.createmod.catnip.outliner.Outline;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


/**
 * Fixing bugs from Steam 'n' Rails; not related to railx, but it is annoying. (my world once stuck into crashed)
 */
@Mixin(TrackEdgePointHighlighter.class)
public class TrackEdgePointHighlighterMixin {
	@WrapOperation(method = "showOutlinesFrom", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content" +
		"/trains/track/TrackTargetingBehaviour;determineGraphLocation()" +
		"Lcom/simibubi/create/content/trains/graph/TrackGraphLocation;"))
	private static TrackGraphLocation preventTargetingAir(
		TrackTargetingBehaviour<?> instance,
		Operation<TrackGraphLocation> original
	) {
		if(instance.getTrackBlockState().getBlock() instanceof ITrackBlock)
			return original.call(instance);
		
		return null;
	}
	
	@WrapOperation(method = "showOutlinesFrom", at = @At(value = "INVOKE", target = "Lnet/createmod/catnip/outliner" +
		"/Outliner;chaseAABB(Ljava/lang/Object;Lnet/minecraft/world/phys/AABB;)" +
		"Lnet/createmod/catnip/outliner/Outline$OutlineParams;", ordinal = 1), require = 0)
	private static Outline.OutlineParams renderFlexiTrackBox(
		Outliner instance,
		Object slot,
		AABB bb,
		Operation<Outline.OutlineParams> original,
		@Local(index = 5) TrackTargetingBehaviour<?> targeting,
		@Local(index = 8) LocalRef<Vec3> trackCenter
	) {
		FlexiTrackEdgePointHighlighter.Result result = FlexiTrackEdgePointHighlighter.showTrackBox(
			instance,
			slot,
			targeting
		);
		if(result != null) {
			trackCenter.set(result.getCenter());
			return result.getParams();
		}
		return original.call(instance, slot, bb);
	}
	
	@WrapOperation(method = "showOutlinesFrom", at = @At(value = "INVOKE", target = "Lnet/createmod/catnip/outliner" +
		"/Outliner;chaseAABB(Ljava/lang/Object;Lnet/minecraft/world/phys/AABB;)" +
		"Lnet/createmod/catnip/outliner/Outline$OutlineParams;", ordinal = 2), require = 0)
	private static Outline.OutlineParams renderFlexiSecondaryTrackBox(
		Outliner instance,
		Object slot,
		AABB bb,
		Operation<Outline.OutlineParams> original,
		@Local(index = 9) SecondaryTrackTargetingBehaviour<?> secondary,
		@Share("secondaryCenter") LocalRef<Vec3> secondaryCenter
	) {
		FlexiTrackEdgePointHighlighter.Result result = FlexiTrackEdgePointHighlighter.showTrackBox(
			instance,
			slot,
			secondary
		);
		if(result != null) {
			secondaryCenter.set(result.getCenter());
			return result.getParams();
		}
		return original.call(instance, slot, bb);
	}
	
	@WrapOperation(method = "showOutlinesFrom", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;" +
		"getCenter()Lnet/minecraft/world/phys/Vec3;", ordinal = 2), require = 0)
	private static Vec3 adjustSecondaryConnectorTarget(
		AABB bb,
		Operation<Vec3> original,
		@Share("secondaryCenter") LocalRef<Vec3> secondaryCenter
	) {
		Vec3 center = secondaryCenter.get();
		return center != null ? center : original.call(bb);
	}
}
