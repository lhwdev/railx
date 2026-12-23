package com.lhwdev.minecraft.railx.compat.loconautics


import com.lhwdev.minecraft.railx.RailXConfig
import com.lycoris.loconautics.trainphysics.rail.RailSeams
import com.lycoris.loconautics.trainphysics.rail.RailSeams.hostIdOf
import com.simibubi.create.content.trains.graph.TrackEdge
import com.simibubi.create.content.trains.graph.TrackNodeLocation
import com.simibubi.create.content.trains.track.BezierConnection
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.server.ServerLifecycleHooks
import java.util.*
import kotlin.math.*


object ScheduleCurveCant {
	@JvmStatic
	val isEnabled: Boolean
		get() = RailXConfig.Server.compat.loconauticsCantScheduleSpeed.isTrue
			&& RailXConfig.Server.common.carriageTilt.isTrue
	
	private val curves = WeakHashMap<BezierConnection, Curve>()
	
	private const val CurveSamples = 16
	private const val CantSampleCount = CurveSamples - 1
	private const val TicksPerSecond = 20.0
	
	
	@JvmStatic
	fun getCurve(edge: TrackEdge): Curve? {
		if(!edge.isTurn) return null
		val turn = edge.turn ?: return null
		return curves.getOrPut(turn) { sampleCurve(edge, turn) }
	}
	
	
	private enum class TrackFrame { Ground, Sublevel }
	
	private fun trackFrame(edge: TrackEdge): TrackFrame? {
		val firstHost = hostIdOf(edge.node1.location)
		val secondHost = hostIdOf(edge.node2.location)
		return when {
			firstHost == null && secondHost == null -> TrackFrame.Ground
			firstHost == null || secondHost == null -> null
			else -> TrackFrame.Sublevel
		}
	}
	
	private fun sampleCurve(edge: TrackEdge, turn: BezierConnection): Curve {
		val samples = when(trackFrame(edge)) {
			TrackFrame.Ground -> GroundCurve()
			TrackFrame.Sublevel -> SublevelCurve()
			null -> NaiveCurve()
		}
		
		// See ScheduleCurveSpeed.sharpest
		var sharpestCurvature = 0.0
		var previousX = Double.NaN
		var previousZ = 0.0
		var last = turn.getPosition(0.0)
		for(index in 1..CurveSamples) {
			val point = turn.getPosition(index.toDouble() / CurveSamples)
			val stepX = point.x - last.x
			val stepZ = point.z - last.z
			
			val lengthSqr = stepX * stepX + stepZ * stepZ
			if(!(lengthSqr > 1.0e-10)) continue
			
			val scale = 1 / sqrt(lengthSqr)
			val headingX = stepX * scale
			val headingZ = stepZ * scale
			
			if(previousX.isFinite()) {
				val dot = previousX * headingX + previousZ * headingZ
				val curvature = acos(dot.coerceIn(-1.0, 1.0)) * scale
				
				sharpestCurvature = max(sharpestCurvature, curvature)
				samples.add(turn, index - 1, curvature, previousX, previousZ, headingX, headingZ)
			}
			
			previousX = headingX
			previousZ = headingZ
			last = point
		}
		
		return samples.finish(sharpestCurvature)
	}
	
	
	abstract class Curve {
		var sharpestCurvature: Double = 0.0
		
		abstract fun add(
			turn: BezierConnection,
			index: Int,
			curvature: Double,
			previousX: Double, previousZ: Double,
			headingX: Double, headingZ: Double,
		)
		
		open fun calculateSpeedCap(edge: TrackEdge, originalCap: Double, gravity: Double): Double = originalCap
		
		open fun finish(sharpestCurvature: Double): Curve = this
	}
	
	private class NaiveCurve() : Curve() {
		constructor(sharpestCurvature: Double) : this() {
			this.sharpestCurvature = sharpestCurvature
		}
		
		override fun add(
			turn: BezierConnection,
			index: Int,
			curvature: Double,
			previousX: Double, previousZ: Double,
			headingX: Double, headingZ: Double,
		) {
		}
		
		override fun finish(sharpestCurvature: Double): Curve {
			this.sharpestCurvature = sharpestCurvature
			return this
		}
	}
	
	private abstract class SampledCurve : Curve() {
		private var used = 0
		private val curvatures = DoubleArray(CantSampleCount)
		private val cantTangents = DoubleArray(CantSampleCount) // tan(inwardCant)
		
		private var validCant = true
		private var isBanked = false
		
		protected open val usesFlatSamples: Boolean
			get() = false
		
		override fun add(
			turn: BezierConnection,
			index: Int,
			curvature: Double,
			previousX: Double, previousZ: Double,
			headingX: Double, headingZ: Double,
		) {
			if(!validCant || !(curvature > 0)) return
			
			val normal = turn.getNormal(index.toDouble() / CurveSamples)
			if(!(normal.y >= 1e-10)) {
				validCant = false
				return
			}
			
			val tangentX = previousX + headingX
			val tangentZ = previousZ + headingZ
			val lengthSqr = tangentX * tangentX + tangentZ * tangentZ
			
			// inward = tangent.rotateY(90deg) * sgn(previous cross heading) / ||tangent||
			val inwardScale = if(lengthSqr >= 1e-7) {
				val bend = previousX * headingZ - previousZ * headingX
				sign(bend) / sqrt(lengthSqr)
			} else 0.0
			val inwardX = -tangentZ * inwardScale
			val inwardZ = tangentX * inwardScale
			
			// tan(cant) = hypot: inward dot normal.xz / leg: normal.y
			val cantTangent = (inwardX * normal.x + inwardZ * normal.z) / normal.y
			
			add(used, curvature, inwardX, inwardZ, cantTangent)
			used++
		}
		
		protected open fun add(index: Int, curvature: Double, inwardX: Double, inwardZ: Double, cantTangent: Double) {
			if(cantTangent != 0.0) isBanked = true
			curvatures[index] = curvature
			cantTangents[index] = cantTangent
		}
		
		override fun finish(sharpestCurvature: Double): Curve {
			if(!validCant || used == 0 || (!isBanked && !usesFlatSamples))
				return NaiveCurve(sharpestCurvature)
			
			this.sharpestCurvature = sharpestCurvature
			return this
		}
		
		protected inline fun capFromSamples(
			originalCap: Double,
			gravity: Double,
			effectiveCant: (index: Int, localCant: Double) -> Double,
		): Double {
			// See CarriageRoll.safeCurveSpeed
			// originalCap = sqrt[hold=max{gN * (roll.half - abs(roll.offset))} / {curvature * roll.height}]
			val flatLimit = originalCap * originalCap * sharpestCurvature
			val gravityPerTick = gravity / (TicksPerSecond * TicksPerSecond)
			
			var minSpeedSquared = Double.POSITIVE_INFINITY
			for(index in 0 until used) {
				val cantTangent = effectiveCant(index, cantTangents[index])
				val lateralLimit = flatLimit + gravityPerTick * cantTangent
				val speedSquared = lateralLimit / curvatures[index]
				minSpeedSquared = min(minSpeedSquared, speedSquared)
			}
			
			return sqrt(max(0.0, minSpeedSquared))
		}
	}
	
	private class GroundCurve : SampledCurve() {
		private var lastOriginalCap = Double.NaN
		private var lastGravity = Double.NaN
		private var lastSpeedCap = Double.NaN
		
		override fun calculateSpeedCap(edge: TrackEdge, originalCap: Double, gravity: Double): Double {
			val reuse = originalCap == lastOriginalCap && gravity == lastGravity
			if(reuse) return lastSpeedCap
			
			val cap = capFromSamples(originalCap, gravity) { _, localCant -> localCant }
			lastSpeedCap = cap
			lastOriginalCap = originalCap
			lastGravity = gravity
			return cap
		}
	}
	
	private class SublevelCurve : SampledCurve() {
		companion object {
			private val AxisX = Vec3(1.0, 0.0, 0.0)
			private val AxisY = Vec3(0.0, 1.0, 0.0)
			private val AxisZ = Vec3(0.0, 0.0, 1.0)
		}
		
		private val inwardX = DoubleArray(CantSampleCount)
		private val inwardZ = DoubleArray(CantSampleCount)
		
		override val usesFlatSamples: Boolean
			get() = true
		
		override fun add(index: Int, curvature: Double, inwardX: Double, inwardZ: Double, cantTangent: Double) {
			super.add(index, curvature, inwardX, inwardZ, cantTangent)
			this.inwardX[index] = inwardX
			this.inwardZ[index] = inwardZ
		}
		
		override fun calculateSpeedCap(edge: TrackEdge, originalCap: Double, gravity: Double): Double {
			if(trackFrame(edge) == null) return originalCap
			val up = getLocalUp(edge.node1.location) ?: return originalCap
			
			return capFromSamples(originalCap, gravity) { index, localCant ->
				val inward = up.x * inwardX[index] + up.z * inwardZ[index]
				val normalUp = up.y + localCant * inward
				if(normalUp <= 1e-6) return originalCap
				
				(localCant * up.y - inward) / normalUp
			}
		}
		
		private fun getLocalUp(location: TrackNodeLocation): Vec3? {
			val level = ServerLifecycleHooks.getCurrentServer()?.getLevel(location.dimension) ?: return null
			val gravity = DimensionPhysicsData.getGravity(level)
			val magnitude = gravity.length()
			if(magnitude <= 1e-6) return null
			
			fun project(axis: Vec3): Double {
				val world = RailSeams.worldDirOf(location, axis)
				return -(gravity.x * world.x + gravity.y * world.y + gravity.z * world.z) / magnitude
			}
			
			return Vec3(project(AxisX), project(AxisY), project(AxisZ))
		}
	}
}
