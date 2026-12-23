package com.lhwdev.minecraft.railx.other

import com.lhwdev.minecraft.railx.common.getNodeLocation
import com.lhwdev.minecraft.railx.utils.minecraft.dimension
import com.simibubi.create.Create
import com.simibubi.create.content.trains.graph.TrackEdge
import com.simibubi.create.content.trains.graph.TrackGraph
import com.simibubi.create.content.trains.track.BezierConnection
import net.minecraft.world.level.LevelAccessor


class TrackEdgeInGraph(val graph: TrackGraph, val edge: TrackEdge) {
	operator fun component1(): TrackGraph = graph
	operator fun component2(): TrackEdge = edge
}


fun BezierConnection.toTrackEdge(level: LevelAccessor): TrackEdgeInGraph? {
	val from = getNodeLocation(t = 0.0, dimension = level.dimension())
	val to = getNodeLocation(t = 1.0, dimension = level.dimension())
	val railways = Create.RAILWAYS.sided(level)
	
	for(graph in railways.getGraphs(level, from)) {
		val fromNode = graph.locateNode(from) ?: continue
		val toNode = graph.locateNode(to) ?: continue
		val edge = graph.getConnectionsFrom(fromNode)?.get(toNode) ?: continue
		if(edge.isTurn) return TrackEdgeInGraph(graph, edge)
	}
	return null
}
