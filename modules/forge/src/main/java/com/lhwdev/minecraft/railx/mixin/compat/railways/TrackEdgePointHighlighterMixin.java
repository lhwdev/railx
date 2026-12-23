package com.lhwdev.minecraft.railx.mixin.compat.railways;


import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.railwayteam.railways.content.qol.TrackEdgePointHighlighter;
import com.simibubi.create.content.trains.graph.TrackGraphLocation;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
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
}
