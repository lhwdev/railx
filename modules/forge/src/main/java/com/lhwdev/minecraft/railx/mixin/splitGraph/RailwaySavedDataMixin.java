package com.lhwdev.minecraft.railx.mixin.splitGraph;

import com.lhwdev.minecraft.railx.splitGraph.RailwayServerGlobals;
import com.lhwdev.minecraft.railx.splitGraph.SplitGraph;
import com.lhwdev.minecraft.railx.splitGraph.TrackGraphForSplitUtils;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.trains.RailwaySavedData;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(RailwaySavedData.class)
public class RailwaySavedDataMixin {
	@ModifyExpressionValue(method = "load(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)" +
		"Lcom/simibubi/create/content/trains/RailwaySavedData;", at = @At(value = "NEW",
		target = "()Lcom/simibubi/create/content/trains/RailwaySavedData;"))
	private static RailwaySavedData captureSavedData(RailwaySavedData original) {
		RailwayServerGlobals.INSTANCE.setSavedData(original);
		return original;
	}
	
	@WrapMethod(method = "load(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)" +
		"Lcom/simibubi/create/content/trains/RailwaySavedData;")
	private static RailwaySavedData load(
		CompoundTag nbt,
		HolderLookup.Provider registries,
		Operation<RailwaySavedData> original
	) {
		try {
			var savedData = original.call(nbt, registries);
			var removedSplitData = RailwayServerGlobals.INSTANCE.getRemovedSplitData();
			if(!SplitGraph.getEnabled()) {
				for(var graph : savedData.getTrackNetworks().values()) {
					if(removedSplitData || TrackGraphForSplitUtils.getConnectedId(graph) != null) {
						savedData.getSignalBlocks()
							.computeIfAbsent(graph.id, id -> new SignalEdgeGroup(id).asFallback());
					}
				}
			}
			if(removedSplitData) savedData.setDirty();
			return savedData;
		} finally {
			RailwayServerGlobals.INSTANCE.setSavedData(null);
			RailwayServerGlobals.INSTANCE.setRemovedSplitData(false);
		}
	}
}
