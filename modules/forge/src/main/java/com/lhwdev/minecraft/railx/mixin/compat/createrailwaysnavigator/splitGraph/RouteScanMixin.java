package com.lhwdev.minecraft.railx.mixin.compat.createrailwaysnavigator.splitGraph;


import com.lhwdev.minecraft.railx.splitGraph.TrackGraphConnectedIdUtils;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.graph.TrackGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(targets = "de.mrjulsen.crn.data.schedule.instruction.RouteScan")
public class RouteScanMixin {
	@Definition(id = "fGraph", field = "Lcom/simibubi/create/content/trains/entity/Train;" +
		"graph:Lcom/simibubi/create/content/trains/graph/TrackGraph;")
	@Definition(id = "graph", local = @Local(type = TrackGraph.class, argsOnly = true))
	@Expression("?.fGraph != graph")
	@WrapOperation(method = "of", at = @At("MIXINEXTRAS:EXPRESSION"), require = 0)
	private static boolean inDifferentGraph(Object left, Object right, Operation<Boolean> original) {
		return original.call(left, right)
			&& !TrackGraphConnectedIdUtils.isReachableTo((TrackGraph) left, (TrackGraph) right);
	}
}
