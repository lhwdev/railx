package com.lhwdev.minecraft.railx.mixin.splitGraph;

import com.lhwdev.minecraft.railx.splitGraph.*;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Navigation;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.*;
import com.simibubi.create.content.trains.station.GlobalStation;
import it.unimi.dsi.fastutil.objects.ReferenceArraySet;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.Pair;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;


@Mixin(Navigation.class)
class NavigationMixin implements SplittingNavigation {
	@Shadow public Train train;
	@Shadow public GlobalStation destination;
	
	
	@Unique
	private MergedTrackGraph railx$currentPathGraph;
	@Unique
	private long[] railx$savedPathGraphs;
	
	@Override
	public @Nullable TrackGraph railx$currentPathGraph() {
		return railx$currentPathGraph;
	}
	
	@ModifyExpressionValue(method = "tick", at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/trains" +
		"/entity/Train;graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;", ordinal = 1, opcode =
		Opcodes.GETFIELD))
	TrackGraph trackGraphForTickGetPoint(TrackGraph original) {
		if(railx$currentPathGraph == null) return original;
		return railx$currentPathGraph;
	}
	
	@ModifyExpressionValue(method = "tick", at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/trains" +
		"/entity/Train;graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;", ordinal = 2, opcode =
		Opcodes.GETFIELD))
	TrackGraph trackGraphForTickSignalScout(TrackGraph original) {
		if(railx$currentPathGraph == null) return original;
		return railx$currentPathGraph;
	}
	
	@ModifyExpressionValue(method = "currentSignalResolved", at = @At(value = "FIELD", target = "Lcom/simibubi" +
		"/create/content/trains/entity/Train;graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;",
		ordinal = 0, opcode = Opcodes.GETFIELD))
	TrackGraph trackGraphForCurrentSignalResolved(TrackGraph original) {
		if(railx$currentPathGraph == null) return original;
		return railx$currentPathGraph;
	}
	
	@ModifyVariable(method = "navigateOptions", at = @At("HEAD"), index = 2, argsOnly = true)
	TrackGraph trackGraphForNavigateOptions(TrackGraph previous) {
		if(railx$currentPathGraph == null) return previous;
		return railx$currentPathGraph;
	}
	
	@Inject(method = "startNavigation", at = @At("RETURN"))
	void updatePathGraph(DiscoveredPath pathTo, CallbackInfoReturnable<Double> cir) {
		if(cir.getReturnValueD() >= 0 && destination != null) railx$savedPathGraphs = null;
		if(SplitGraph.getEnabled() && pathTo instanceof SlotObjects.SplitDiscoveredPath splitPath) {
			railx$currentPathGraph = new MergedTrackGraphImpl(splitPath.getGraphs());
		} else {
			railx$currentPathGraph = null;
		}
	}
	
	@Inject(method = "cancelNavigation", at = @At("RETURN"))
	void onCancelNavigation(CallbackInfo ci) {
		railx$currentPathGraph = null;
	}
	
	@ModifyExpressionValue(method = "findPathTo(Ljava/util/ArrayList;D)" +
		"Lcom/simibubi/create/content/trains/graph/DiscoveredPath;",
		at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/trains/entity/Train;" +
			"graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;", ordinal = 0, opcode = Opcodes.GETFIELD))
	TrackGraph trackGraphForFindPathTo(TrackGraph original) {
		var graph = original;
		if(graph == null || !SplitGraph.getEnabled()) return graph;
		
		if(graph instanceof AllConnectedTrackGraphs merged) graph = merged.getBase(); // temporary
		if(TrackGraphForSplitUtils.getConnectedGraphs(graph).isEmpty())
			return graph;
		return new PropagatingTrackGraph(Create.RAILWAYS, graph);
	}
	
	@WrapOperation(method = "findPathTo(Ljava/util/ArrayList;D)" +
		"Lcom/simibubi/create/content/trains/graph/DiscoveredPath;", at = @At(value = "INVOKE", target = "Lcom" +
		"/simibubi/create/content/trains/entity/Navigation;search(DDZLjava/util/ArrayList;" +
		"Lcom/simibubi/create/content/trains/entity/Navigation$StationTest;)V"))
	void provideGraphForFindPathTo(
		Navigation instance,
		double maxDistance,
		double maxCost,
		boolean forward,
		ArrayList<GlobalStation> destinations,
		Navigation.StationTest stationTest,
		Operation<Void> original,
		@Local(index = 4) TrackGraph graph
	) {
		var previous = train.graph;
		if(!SplitGraph.getEnabled() || graph == previous) {
			original.call(instance, maxDistance, maxCost, forward, destinations, stationTest);
			return;
		}
		train.graph = graph;
		try {
			original.call(instance, maxDistance, maxCost, forward, destinations, stationTest);
		} finally {
			train.graph = previous;
		}
	}
	
	@ModifyExpressionValue(method = "lambda$findPathTo$5", at = @At(value = "NEW", target = "(DDLjava/util/List;" +
		"Lcom/simibubi/create/content/trains/station/GlobalStation;)" +
		"Lcom/simibubi/create/content/trains/graph/DiscoveredPath;"))
	private static DiscoveredPath createFoundPath(
		DiscoveredPath original,
		@Local(index = 1, argsOnly = true) TrackEdge initialEdge,
		@Local(index = 2, argsOnly = true) TrackGraph graph,
		@Local(index = 9, argsOnly = true) Map<TrackEdge, Pair<Boolean, Couple<TrackNode>>> reachedVia,
		@Local(index = 10, argsOnly = true) Pair<Couple<TrackNode>, TrackEdge> currentEntry
	) {
		if(!SplitGraph.getEnabled() || original.getClass() != DiscoveredPath.class) return original;
		if(TrackGraphForSplitUtils.getConnectedGraphs(graph).isEmpty()) return original;
		
		var graphs = new ReferenceArraySet<TrackGraph>();
		graphs.add(MergedTrackGraph.getBase(graph));
		
		var currentEdge = currentEntry.getSecond();
		while(currentEdge != initialEdge) {
			var backTrack = reachedVia.get(currentEdge);
			if(backTrack == null) break;
			var toReach = backTrack.getSecond();
			if(toReach.getSecond() instanceof SplittingTrackNode split) {
				var otherGraph = Create.RAILWAYS.trackNetworks.get(split.getOtherGraph());
				if(otherGraph != null) graphs.add(otherGraph);
			}
			currentEdge = graph.getConnection(toReach);
		}
		
		return new SlotObjects.SplitDiscoveredPath(original, graphs);
	}
	
	@ModifyExpressionValue(method = "search(DDZLjava/util/ArrayList;" +
		"Lcom/simibubi/create/content/trains/entity/Navigation$StationTest;)V", at = @At(value = "FIELD", target =
		"Lcom/simibubi/create/content/trains/entity/Train;graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;",
		ordinal = 0, opcode = Opcodes.GETFIELD))
	TrackGraph trackGraphForSearch(TrackGraph original) {
		var graph = original;
		if(graph == null || !SplitGraph.getEnabled()) return graph;
		if(graph instanceof PropagatingTrackGraph)
			return graph; // called from findPathTo; reusing graph to provide graphs to backTracking
		if(graph instanceof AllConnectedTrackGraphs merged) graph = merged.getBase(); // temporary
		if(TrackGraphForSplitUtils.getConnectedGraphs(graph).isEmpty())
			return graph;
		
		return new PropagatingTrackGraph(Create.RAILWAYS, graph);
	}
	
	@Definition(id = "otherTrain", local = @Local(type = Train.class, index = 13))
	@Definition(id = "fGraph", field = "Lcom/simibubi/create/content/trains/entity/Train;" +
		"graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;")
	@Definition(id = "graph", local = @Local(type = TrackGraph.class, index = 8))
	@Expression("otherTrain.fGraph != graph")
	@ModifyExpressionValue(method = "search(DDZLjava/util/ArrayList;" +
		"Lcom/simibubi/create/content/trains/entity/Navigation$StationTest;)V",
		at = @At(value = "MIXINEXTRAS:EXPRESSION"), require = 0)
	boolean isTrainNotReachable(
		boolean original, @Local(index = 8) TrackGraph graph,
		@Local(index = 13) Train otherTrain
	) {
		return original && !TrackGraphConnectedIdUtils.isReachableTo(graph, otherTrain.graph);
	}
	
	@ModifyExpressionValue(method = "search(DDZLjava/util/ArrayList;" +
		"Lcom/simibubi/create/content/trains/entity/Navigation$StationTest;)V", at = @At(value = "INVOKE", target =
		"Lcom/simibubi/create/content/trains/entity/Train;getEndpointEdges()Lnet/createmod/catnip/data/Couple;"),
		require = 0)
	Couple<Couple<TrackNode>> getEndpointEdgesForTrainCost(
		Couple<Couple<TrackNode>> original,
		@Local(index = 13) Train train,
		@Local(index = 8) TrackGraph searchGraph
	) {
		if(!SplitGraph.getEnabled()) return original;
		
		var first = original.getFirst();
		var second = original.getSecond();
		var leading = train.carriages.getFirst().getLeadingPoint();
		var trailing = train.carriages.getLast().getTrailingPoint();
		
		var firstWithGraph = railx$withEndpointGraph(first, leading, train.graph, searchGraph);
		var secondWithGraph = railx$withEndpointGraph(second, trailing, train.graph, searchGraph);
		return firstWithGraph == first && secondWithGraph == second
			? original : Couple.create(firstWithGraph, secondWithGraph);
	}
	
	@Unique
	private static Couple<TrackNode> railx$withEndpointGraph(
		Couple<TrackNode> nodes,
		TravellingPoint point,
		TrackGraph fallback,
		TrackGraph searchGraph
	) {
		if(nodes instanceof SlotObjects.TrainEndpointEdge) return nodes;
		if(nodes.getFirst() != point.node1 || nodes.getSecond() != point.node2) return nodes;
		
		var graph = TravelingPointSplitUtils.getDestinationGraph(point);
		if(graph == null) graph = fallback;
		return graph == null || graph == searchGraph ? nodes : new SlotObjects.TrainEndpointEdge(graph, nodes);
	}
	
	@WrapOperation(method = "lambda$search$7", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content" +
		"/trains/graph/TrackGraph;getConnection(Lnet/createmod/catnip/data/Couple;)" +
		"Lcom/simibubi/create/content/trains/graph/TrackEdge;"), require = 0)
	private static TrackEdge getConnectionForTrainCost(
		TrackGraph instance,
		Couple<TrackNode> nodes,
		Operation<TrackEdge> original,
		@Local(index = 3, argsOnly = true) Couple<TrackNode> endpointEdge
	) {
		if(endpointEdge instanceof SlotObjects.TrainEndpointEdge endpoint)
			return original.call(endpoint.getGraph(), nodes);
		return original.call(instance, nodes);
	}
	
	@Inject(method = "write", at = @At("RETURN"))
	void onWrite(DimensionPalette dimensions, CallbackInfoReturnable<CompoundTag> cir) {
		if(railx$savedPathGraphs != null && SplitGraph.keepSavedData()) {
			cir.getReturnValue().putLongArray("railx:PathGraphs", railx$savedPathGraphs);
			return;
		}
		if(destination != null && railx$currentPathGraph != null && SplitGraph.keepSavedData()) {
			var graphs = railx$currentPathGraph.getGraphs();
			var graphsIt = graphs.iterator();
			var bytes = new long[graphs.size() * 2];
			for(int i = 0; i < bytes.length; i += 2) {
				var uuid = graphsIt.next().id;
				bytes[i] = uuid.getMostSignificantBits();
				bytes[i + 1] = uuid.getLeastSignificantBits();
			}
			cir.getReturnValue().putLongArray("railx:PathGraphs", bytes);
		}
	}
	
	@Inject(method = "read", at = @At("HEAD"))
	void onRead(CompoundTag tag, TrackGraph graph, DimensionPalette dimensions, CallbackInfo ci) {
		railx$savedPathGraphs = null;
		if(tag.contains("railx:PathGraphs") && SplitGraph.keepSavedData()) {
			var bytes = tag.getLongArray("railx:PathGraphs");
			if(!SplitGraph.getEnabled() || !tag.contains("Destination")) {
				railx$savedPathGraphs = bytes;
				return;
			}
			if(graph == null) return;
			var trackNetworks = railx$getGraphForRead();
			var graphs = new ArrayList<TrackGraph>();
			for(int i = 0; i < bytes.length; i += 2) {
				var uuid = new UUID(bytes[i], bytes[i + 1]);
				var pathGraph = trackNetworks.get(uuid);
				if(pathGraph != null) graphs.add(pathGraph);
			}
			if(!graphs.isEmpty()) railx$currentPathGraph = new MergedTrackGraphImpl(graphs);
		}
	}
	
	@ModifyVariable(method = "read", at = @At("HEAD"), index = 2, argsOnly = true)
	TrackGraph getGraphForRead(TrackGraph graph, @Local(argsOnly = true) CompoundTag tag) {
		if(!SplitGraph.getEnabled()) return tag.contains("railx:PathGraphs") ? null : graph;
		if(graph == null) return null;
		return new AllConnectedTrackGraphs(Create.RAILWAYS, graph);
	}
	
	@Inject(method = "read", at = @At("RETURN"))
	void interruptDisabledPath(CallbackInfo ci, @Local(argsOnly = true) CompoundTag tag) {
		if(SplitGraph.getEnabled() || !tag.contains("railx:PathGraphs") || !tag.contains("Destination")) return;
		train.runtime.transitInterrupted();
		train.reservedSignalBlocks.clear();
	}
	
	@ModifyVariable(method = "read", at = @At(value = "INVOKE", target = "Ljava/util/List;clear()V", shift =
		At.Shift.AFTER), index = 2, argsOnly = true)
	TrackGraph updatePathGraphForRead(TrackGraph graph) {
		if(!SplitGraph.getEnabled()) return graph;
		var trackNetworks = railx$getGraphForRead();
		return new PropagatingTrackGraphForNavigationRead(trackNetworks, graph);
	}
	
	@Unique
	private Map<UUID, TrackGraph> railx$getGraphForRead() {
		var trackNetworks = Create.RAILWAYS.trackNetworks;
		if(trackNetworks.isEmpty()) {
			var sd = RailwayServerGlobals.INSTANCE.getSavedData();
			if(sd != null) trackNetworks = sd.getTrackNetworks();
		}
		return trackNetworks;
	}
}
