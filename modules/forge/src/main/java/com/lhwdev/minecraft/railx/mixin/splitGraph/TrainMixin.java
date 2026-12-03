package com.lhwdev.minecraft.railx.mixin.splitGraph;

import com.lhwdev.minecraft.railx.splitGraph.*;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.entity.*;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import com.simibubi.create.content.trains.station.GlobalStation;
import it.unimi.dsi.fastutil.objects.ReferenceArraySet;
import kotlin.collections.CollectionsKt;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;


@SuppressWarnings("DataFlowIssue")
@Mixin(Train.class)
public abstract class TrainMixin {
	
	@Shadow public UUID id;
	@Shadow public Component name;
	@Shadow public boolean derailed;
	@Shadow public TrackGraph graph;
	@Shadow public List<Carriage> carriages;
	
	@Shadow public Navigation navigation;
	@Shadow public ScheduleRuntime runtime;
	@Shadow public TrainStatus status;
	
	@Shadow public int migrationCooldown;
	@Shadow List<TrainMigration> migratingPoints;
	@Shadow public boolean updateSignalBlocks;
	
	@Shadow
	public abstract GlobalStation getCurrentStation();
	
	
	@Unique
	private TrackGraph railx$graph;
	
	
	@Inject(method = "read", at = @At("RETURN"))
	private static void afterRead(CallbackInfoReturnable<Train> cir) {
		var train = cir.getReturnValue();
		var self = (TrainMixin) (Object) train;
		self.railx$validateLoadedPoints(train);
		self.railx$graph = train.graph;
	}
	
	@Unique
	private void railx$validateLoadedPoints(Train train) {
		var graph = train.graph;
		if(graph == null) return;
		boolean splitEnabled = SplitGraph.getEnabled();
		
		var invalidPoint = new MutableBoolean();
		train.forEachTravellingPoint(point -> {
			if(point.edge == null || point.node1 == null || point.node2 == null) {
				invalidPoint.setTrue();
			} else if(!splitEnabled) {
				Map<TrackNode, TrackEdge> connections = graph.getConnectionsFrom(point.node1);
				if(connections == null || connections.get(point.node2) != point.edge) {
					invalidPoint.setTrue();
				}
			}
		});
		
		if(invalidPoint.isTrue()) {
			train.navigation.cancelNavigation();
			migratingPoints.clear();
			train.graph = null;
			train.derailed = true;
			train.forEachTravellingPoint(point -> {
				point.node1 = null;
				point.node2 = null;
				point.edge = null;
			});
		} else if(splitEnabled) {
			var found = new ReferenceArraySet<TrackGraph>();
			found.add(MergedTrackGraph.getBase(graph));
			railx$addAllTrackGraphs(found);
			railx$updateGraphFromPoints(graph, found);
		}
	}
	
	@Inject(method = "tick", at = @At("RETURN"))
	void onTick(Level level, CallbackInfo ci) {
		if(!SplitGraph.getEnabled()) return;
		var previous = this.graph;
		if(previous == null || previous != railx$graph) {
			// TODO: some guessing needed?
			railx$setAllPointDestinations(null);
			railx$graph = previous;
			return;
		}
		
		var found = new ReferenceArraySet<@Nullable TrackGraph>();
		railx$addAllTrackGraphs(found);
		railx$updateGraphFromPoints(previous, found);
		railx$graph = graph;
	}
	
	@Unique
	private void railx$addAllTrackGraphs(ReferenceArraySet<@Nullable TrackGraph> found) {
		for(var carriage : carriages) {
			found.add(TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getFirst().leading()));
			found.add(TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getFirst().trailing()));
			if(!carriage.isOnTwoBogeys()) continue;
			found.add(TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getSecond().leading()));
			found.add(TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getSecond().trailing()));
		}
	}
	
	@Unique
	private void railx$updateGraphFromPoints(TrackGraph previous, ReferenceArraySet<@Nullable TrackGraph> found) {
		if(previous instanceof MergedTrackGraph mergedBase) {
			MutableMergedTrackGraph merged;
			if(mergedBase instanceof MutableMergedTrackGraph m) merged = m;
			else merged = new MutableMergedTrackGraph(new ArrayList<>(mergedBase.getGraphs()));
			
			if(found.size() == 1) {
				var single = found.iterator().next();
				if(single == null) single = merged.getBase(); // undefined behavior
				this.graph = single;
				railx$setAllPointDestinations(null);
				return;
			}
			var graphs = merged.getGraphs();
			
			int i;
			for(i = 0; i < graphs.size(); i++) {
				var prev = graphs.get(i);
				if(!found.contains(prev)) break;
			}
			
			if(i == graphs.size() && i == found.size()) return;
			
			var base = i == 0 ? graphs.getFirst() : null;
			graphs.subList(i, graphs.size()).clear();
			for(int j = 0; j < i; j++) found.remove(graphs.get(j));
			for(var foundGraph : found) {
				if(foundGraph == null) {
					if(base != null) {
						graphs.addFirst(base);
						base = null;
					}
				} else {
					graphs.add(foundGraph);
					if(foundGraph == base) base = null;
				}
			}
			var first = graphs.getFirst();
			if(graphs.size() == 1) this.graph = first;
			else this.graph = merged.id.equals(first.id) ? merged : new MutableMergedTrackGraph(graphs);
		} else {
			if(found.size() == 1) {
				var single = found.iterator().next();
				if(single != null) this.graph = single;
				return;
			}
			
			var graphs = new ArrayList<TrackGraph>();
			graphs.add(previous);
			var hasNull = false;
			for(var graph : found) {
				if(graph == null) {
					hasNull = true;
					continue;
				}
				if(graph == previous) continue;
				graphs.add(graph);
			}
			if(graphs.size() == 1) {
				railx$setAllPointDestinations(null);
				return;
			}
			if(hasNull) railx$replaceAllPointDestinations(null, previous);
			this.graph = new MutableMergedTrackGraph(graphs);
		}
	}
	
	@Unique
	private void railx$setAllPointDestinations(TrackGraph to) {
		for(var carriage : carriages) {
			TravelingPointSplitUtils.setDestinationGraph((carriage.bogeys.getFirst().leading()), to);
			TravelingPointSplitUtils.setDestinationGraph((carriage.bogeys.getFirst().trailing()), to);
			if(!carriage.isOnTwoBogeys()) continue;
			TravelingPointSplitUtils.setDestinationGraph((carriage.bogeys.getSecond().leading()), to);
			TravelingPointSplitUtils.setDestinationGraph((carriage.bogeys.getSecond().trailing()), to);
		}
	}
	
	@Unique
	private void railx$replaceAllPointDestinations(TrackGraph from, TrackGraph to) {
		for(var carriage : carriages) {
			if(from == TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getFirst().leading()))
				TravelingPointSplitUtils.setDestinationGraph(carriage.bogeys.getFirst().leading(), to);
			if(from == TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getFirst().trailing()))
				TravelingPointSplitUtils.setDestinationGraph(carriage.bogeys.getFirst().trailing(), to);
			if(!carriage.isOnTwoBogeys()) continue;
			if(from == TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getSecond().leading()))
				TravelingPointSplitUtils.setDestinationGraph(carriage.bogeys.getSecond().leading(), to);
			if(from == TravelingPointSplitUtils.getDestinationGraph(carriage.bogeys.getSecond().trailing()))
				TravelingPointSplitUtils.setDestinationGraph(carriage.bogeys.getSecond().trailing(), to);
		}
	}
	
	
	@ModifyExpressionValue(method = {"tickOccupiedObservers", "updateNavigationTarget", "getCurrentStation"},
		at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/trains/entity/Train;" +
			"graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;", opcode = Opcodes.GETFIELD))
	TrackGraph getPathGraph(TrackGraph original) {
		var pathGraph = ((SplittingNavigation) navigation).railx$currentPathGraph();
		if(pathGraph != null) return pathGraph;
		return original;
	}
	
	@ModifyExpressionValue(method = "collectInitiallyOccupiedSignalBlocks", at = @At(value = "FIELD", target = "Lcom" +
		"/simibubi/create/content/trains/entity/Train;graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;"))
	TrackGraph getGraphForCollectInitiallyOccupiedSignalBlocks(TrackGraph original) {
		return getPathGraph(original);
	}
	
	@ModifyExpressionValue(method = "collectInitiallyOccupiedSignalBlocks", at = @At(value = "NEW", target = "(Lcom" +
		"/simibubi/create/content/trains/graph/TrackNode;Lcom/simibubi/create/content/trains/graph/TrackNode;" +
		"Lcom/simibubi/create/content/trains/graph/TrackEdge;DZ)" +
		"Lcom/simibubi/create/content/trains/entity/TravellingPoint;"))
	TravellingPoint createTravelingPointForCollectInitiallyOccupiedSignalBlocks(TravellingPoint original) {
		if(!SplitGraph.getEnabled()) return original;
		return new MovingTravellingPoint(original);
	}
	
	
	@Definition(id = "train", local = @Local(type = Train.class, index = 9))
	@Definition(id = "graph", field = "Lcom/simibubi/create/content/trains/entity/Train;" +
		"graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;")
	@Expression("train.graph != this.graph")
	@ModifyExpressionValue(method = "findCollidingTrain", at = @At(value = "MIXINEXTRAS:EXPRESSION"), require = 0)
	boolean isCollidingTrainNotReachableTo(boolean original, @Local(index = 9) Train train) {
		return original && !TrackGraphConnectedIdUtils.isReachableTo(train.graph, graph);
	}
	
	@ModifyExpressionValue(method = "lambda$detachFromTracks$22", at = @At(value = "NEW", target = "(Lcom/simibubi" +
		"/create/content/trains/entity/TravellingPoint;)Lcom/simibubi/create/content/trains/entity/TrainMigration;"))
	TrainMigration createTrainMigration(
		TrainMigration original,
		@Local(argsOnly = true, index = 1) TravellingPoint tp
	) {
		if(!SplitGraph.getEnabled() || !(graph instanceof MergedTrackGraph merged)) return original;
		var pointGraph = TravelingPointSplitUtils.getDestinationGraph(tp);
		((TrainMigrationForSplit) original)
			.railx$setGraphIndex(pointGraph == null ? 0 : CollectionsKt.indexOf(merged.getGraphs(), pointGraph));
		return original;
	}
	
	/**
	 * @author lhwdev
	 * @reason whole overhaul
	 */
	@Inject(method = "reattachToTracks", at = @At("HEAD"), cancellable = true)
	public void onReattachToTracks(Level level, CallbackInfo ci) {
		if(!SplitGraph.getEnabled() || migrationCooldown > 0 || migratingPoints.isEmpty()) return;
		
		var result = TrainSplitUtils.INSTANCE.reattachToTracks((Train) (Object) this, level, migratingPoints);
		if(result == null) return;
		
		var graphs = result.getGraphs();
		if(graphs.size() == 1) {
			graph = graphs.values().iterator().next();
		} else {
			graph = new MutableMergedTrackGraph(new ArrayList<>(graphs.values()));
		}
		railx$graph = graph;
		migratingPoints.clear();
		if(derailed) {
			status.successfulNavigation();
			derailed = false;
		}
		if(runtime.getSchedule() != null && runtime.state == ScheduleRuntime.State.IN_TRANSIT)
			runtime.state = ScheduleRuntime.State.PRE_TRANSIT;
		var currentStation = getCurrentStation();
		if(currentStation != null)
			currentStation.reserveFor((Train) (Object) this);
		updateSignalBlocks = true;
		migrationCooldown = 0;
		
		ci.cancel();
	}
}
