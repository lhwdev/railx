package com.lhwdev.minecraft.railx.mixin.compat.loconautics.flexiTrack;

import com.llamalad7.mixinextras.sugar.Local;
import com.lycoris.loconautics.trainphysics.rail.RailSeams;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;


@Mixin(value = RailSeams.class, remap = false)
public class RailSeamsMixin {
	@ModifyArg(method = "inPlotGrid(Ldev/ryanhcode/sable/api/sublevel/SubLevelContainer;" +
		"Lcom/simibubi/create/content/trains/graph/TrackNodeLocation;)Z",
		at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/sublevel/SubLevelContainer;inBounds(II)Z"),
		index = 0)
	private static int correctPlotChunkX(int original, @Local(argsOnly = true) TrackNodeLocation node) {
		return SectionPos.posToSectionCoord(node.getLocation().x);
	}
	
	@ModifyArg(method = "inPlotGrid(Ldev/ryanhcode/sable/api/sublevel/SubLevelContainer;" +
		"Lcom/simibubi/create/content/trains/graph/TrackNodeLocation;)Z",
		at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/sublevel/SubLevelContainer;inBounds(II)Z"),
		index = 1)
	private static int correctPlotChunkZ(int original, @Local(argsOnly = true) TrackNodeLocation node) {
		return SectionPos.posToSectionCoord(node.getLocation().z);
	}
}
