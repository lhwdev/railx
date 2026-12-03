@file:JvmName("TrackGraphConnectedIdUtils")

package com.lhwdev.minecraft.railx.splitGraph

import com.lhwdev.minecraft.railx.registry.AllPackets
import com.lhwdev.minecraft.railx.registry.RailXPacketType
import com.lhwdev.minecraft.railx.utils.minecraft.StreamCodecs
import com.simibubi.create.Create
import com.simibubi.create.CreateClient
import com.simibubi.create.content.trains.entity.Train
import com.simibubi.create.content.trains.graph.TrackGraph
import com.simibubi.create.content.trains.signal.SignalEdgeGroup
import net.createmod.catnip.net.base.BasePacketPayload
import net.createmod.catnip.net.base.ClientboundPacketPayload
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.UUIDUtil
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.neoforged.neoforge.network.PacketDistributor
import java.util.*


fun TrackGraph.updateConnectedIdForAllConnected(connectedId: UUID) {
	val manager = Create.RAILWAYS
	val visited = mutableSetOf<UUID>()
	val frontier = ArrayDeque<TrackGraph>().also { it += this }
	val packet = TrackGraphConnectedId.packetFor(connectedId)
	while(frontier.isNotEmpty()) {
		val current = frontier.removeFirst()
		if(!visited.add(current.id)) continue
		if(current.connectedId != connectedId) {
			current.connectedId = connectedId
			packet.graphs += current.id
		}
		
		current.connectedGraphs.mapNotNullTo(frontier) { manager.trackNetworks[it] }
	}
}

val TrackGraph.baseGraph: TrackGraph
	get() = if(this is MergedTrackGraphBase) base else this

val TrackGraph.rootGraph: TrackGraph
	get() {
		var limit = 0
		var graph = this
		while(graph is MergedTrackGraphBase) {
			graph = graph.base
			if(++limit > 100) throw IllegalStateException("recursive track graph")
		}
		return graph
	}

infix fun TrackGraph?.isReachableTo(other: TrackGraph?): Boolean {
	if(!SplitGraph.enabled) return false
	if(this == null) return false
	if(other == null) return false
	if(this == other) return true
	
	val base = rootGraph
	val otherBase = other.rootGraph
	if(base === otherBase) return true
	return base.connectedId?.let { it == otherBase.connectedId } == true
}

infix fun Train.isReachableTo(other: Train): Boolean =
	graph isReachableTo other.graph


/**
 * All connected graphs have same connected id. So to say, when graph A and B are connected via splitting node, they
 * have same `connectedId`.
 */
object TrackGraphConnectedId {
	private var packet: TrackGraphConnectedIdPacket? = null
	
	
	internal fun onTick() {
		packet?.let {
			if(SplitGraph.enabled) PacketDistributor.sendToAllPlayers(it)
			packet = null
		}
	}
	
	fun packetFor(connectedId: UUID?): TrackGraphConnectedIdPacket {
		packet?.let { packet ->
			if(packet.id == connectedId) return packet
			if(SplitGraph.enabled) PacketDistributor.sendToAllPlayers(packet)
		}
		val packet = TrackGraphConnectedIdPacket(graphs = mutableListOf(), connectedId)
		this.packet = packet
		return packet
	}
	
	fun connectedIdChanged(graph: TrackGraph) {
		val connectedId = graph.connectedId
		val graphs = packetFor(connectedId).graphs
		if(graph.id !in graphs) graphs += graph.id
	}
	
	fun connectedGraphRemoved(graph: TrackGraph, @Suppress("unused") otherId: UUID) {
		val manager = Create.RAILWAYS
		val allConnected = graph.allConnectedGraphsIncludingSelf(manager)
		if(allConnected.size == 1) {
			graph.connectedId = null
			connectedIdChanged(graph)
			
			if(!manager.signalEdgeGroups.containsKey(graph.id)) {
				val group = SignalEdgeGroup(graph.id).asFallback()
				manager.signalEdgeGroups[graph.id] = group
				manager.sync.edgeGroupCreated(graph.id, group.color)
			}
			return
		}
		
		updateConnectedGraphs(graph, allConnected)
	}
	
	fun updateConnectedGraphs(
		graph: TrackGraph,
		allConnected: Set<TrackGraph> = graph.allConnectedGraphsIncludingSelf(Create.RAILWAYS),
	) {
		val previousMaster = Create.RAILWAYS.trackNetworks[graph.connectedId]
		if(previousMaster == null || previousMaster !in allConnected) {
			val master = allConnected.maxBy { it.nodes.size }
			val packet = packetFor(master.id)
			for(other in allConnected) {
				if(other.connectedId == master.id) continue
				other.connectedId = master.id
				packet.graphs += other.id
			}
		}
	}
	
	fun transferAll(from: TrackGraph, into: TrackGraph) {
		val manager = Create.RAILWAYS
		if(from.connectedId == from.id) {
			val allConnected = from.allConnectedGraphsIncludingSelf(manager)
			var master = allConnected.maxBy { it.nodes.size }
			if(master == from) master = into
			val packet = packetFor(master.id)
			into.connectedId = master.id
			packet.graphs += into.id
			
			for(other in allConnected) {
				other.connectedId = master.id
				packet.graphs += other.id
			}
		}
	}
}

class TrackGraphConnectedIdPacket(val graphs: MutableList<UUID>, val id: UUID?) :
	ClientboundPacketPayload {
	companion object : RailXPacketType<TrackGraphConnectedIdPacket>() {
		override val streamCodec = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), TrackGraphConnectedIdPacket::graphs,
			StreamCodecs.nullable(UUIDUtil.STREAM_CODEC), TrackGraphConnectedIdPacket::id,
			::TrackGraphConnectedIdPacket,
		)
	}
	
	override fun handle(player: LocalPlayer?) {
		val trackNetworks = CreateClient.RAILWAYS.trackNetworks
		for(graphId in graphs) {
			val graph = trackNetworks[graphId] ?: continue
			graph.connectedId = id
		}
	}
	
	override fun getTypeProvider(): BasePacketPayload.PacketTypeProvider =
		AllPackets.TrackGraphConnectedId
}
