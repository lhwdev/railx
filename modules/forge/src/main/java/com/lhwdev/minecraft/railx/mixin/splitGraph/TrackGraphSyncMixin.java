package com.lhwdev.minecraft.railx.mixin.splitGraph;

import com.lhwdev.minecraft.railx.splitGraph.*;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.graph.*;
import net.createmod.catnip.data.Pair;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(TrackGraphSync.class)
public abstract class TrackGraphSyncMixin implements SplitTrackGraphSync {
	@Shadow
	protected abstract void flushGraphPacket(TrackGraph graph);
	
	@Shadow private TrackGraphSyncPacket currentGraphSyncPacket;
	
	@Override
	public void railx$connectedIdChanged(@NotNull TrackGraph graph) {
		if(!SplitGraph.getEnabled()) return;
		flushGraphPacket(graph);
		((SplitTrackGraphSyncPacket) currentGraphSyncPacket)
			.railx$setConnectedId(TrackGraphForSplitUtils.getConnectedId(graph));
	}
	
	@Inject(method = "sendFullGraphTo", at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/trains" +
		"/graph/TrackGraphSyncPacket;fullWipe:Z", shift = At.Shift.AFTER, opcode = Opcodes.PUTFIELD))
	void sendFullGraphTo(TrackGraph graph, ServerPlayer player, CallbackInfo ci, @Local TrackGraphSyncPacket packet) {
		((SplitTrackGraphSyncPacket) packet)
			.railx$setConnectedId(SplitGraph.getEnabled() ? TrackGraphForSplitUtils.getConnectedId(graph) : null);
	}
	
	@ModifyExpressionValue(method = "nodeAdded", at = @At(value = "INVOKE", target = "Lnet/createmod/catnip/data" +
		"/Pair;of(Ljava/lang/Object;Ljava/lang/Object;)Lnet/createmod/catnip/data/Pair;", ordinal = 0))
	Pair<TrackNodeLocation, Vec3> addNodeToNodeAdded(
		Pair<TrackNodeLocation, Vec3> original,
		@Local(argsOnly = true) TrackNode node
	) {
		return railx$withSplitNode(original, node);
	}
	
	@ModifyExpressionValue(method = "sendFullGraphTo", at = @At(value = "INVOKE", target = "Lnet/createmod/catnip/data"
		+ "/Pair;of(Ljava/lang/Object;Ljava/lang/Object;)Lnet/createmod/catnip/data/Pair;", ordinal = 0))
	Pair<TrackNodeLocation, Vec3> addNodeToFullGraph(
		Pair<TrackNodeLocation, Vec3> original,
		@Local TrackNode node
	) {
		return railx$withSplitNode(original, node);
	}
	
	@Unique
	private Pair<TrackNodeLocation, Vec3> railx$withSplitNode(Pair<TrackNodeLocation, Vec3> original, TrackNode node) {
		if(SplitGraph.getEnabled() && node instanceof SplittingTrackNode split)
			return new SlotObjects.TrackGraphSyncPacketSplitNodePair(
				split.data(),
				original.getFirst(),
				original.getSecond()
			);
		
		return original;
	}
}
