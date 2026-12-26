package com.lhwdev.minecraft.railx.compat.loconautics


import com.lhwdev.minecraft.railx.RailXConfig
import com.lycoris.loconautics.trainphysics.rail.RailSeams
import com.lycoris.loconautics.trainphysics.rail.RailSeams.hostIdOf
import com.simibubi.create.content.trains.graph.TrackEdge
import com.simibubi.create.content.trains.track.BezierConnection
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData
import net.neoforged.neoforge.server.ServerLifecycleHooks
import org.joml.Vector3d
import java.util.*
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sqrt


/**
 * Speed cap resolver, according to track cant and sublevel orientation.
 */
object ScheduleCurveCant {
	@Suppress("FunctionName")
	interface Plan {
		/** Gravity divided by flat lateral acceleration. */
		fun `railx$getGravityRatio`(): Double
	}
	
	@JvmStatic
	val isEnabled: Boolean
		get() = RailXConfig.Server.compat.loconauticsCantScheduleSpeed.isTrue
			&& RailXConfig.Server.common.carriageTilt.isTrue
	
	private val curves = WeakHashMap<BezierConnection, Curve>()
	
	private const val CurveSamples = 16
	private const val CantSampleCount = CurveSamples - 1
	private const val MinCurvature = 1.0e-6 // see CarriageRoll.safeCurveSpeed
	
	
	@JvmStatic
	fun effectiveCurvature(edge: TrackEdge?, curvature: Double, plan: Plan): Double {
		if(!isEnabled) return curvature
		if(curvature < MinCurvature || !curvature.isFinite()) return curvature
		if(edge == null || !edge.isTurn) return curvature
		
		val turn = edge.turn ?: return curvature
		
		val curve = curves.getOrPut(turn) { sampleCurve(edge, turn) }
			as? SampledCurve ?: return curvature
		
		val gravityRatio = plan.`railx$getGravityRatio`()
		if(!gravityRatio.isFinite() || gravityRatio <= 0.0) return curvature
		
		val adjusted = curvature * curve.curvatureFactor(edge, gravityRatio)
		if(adjusted.isNaN()) return curvature
		
		return max(MinCurvature, adjusted)
	}
	
	
	private enum class TrackFrame { Ground, Sublevel }
	
	private fun trackFrame(edge: TrackEdge): TrackFrame? {
		val firstPlot = RailSeams.inPlotGrid(edge.node1.location)
		val secondPlot = RailSeams.inPlotGrid(edge.node2.location)
		return when {
			!firstPlot && !secondPlot -> TrackFrame.Ground
			firstPlot != secondPlot -> null
			else -> TrackFrame.Sublevel
		}
	}
	
	private fun sampleCurve(edge: TrackEdge, turn: BezierConnection): Curve {
		val samples = when(trackFrame(edge)) {
			TrackFrame.Ground -> GroundCurve()
			TrackFrame.Sublevel -> SublevelCurve()
			null -> return Unadjusted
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
			if(!(lengthSqr > 1.0e-12)) {
				last = point
				continue
			}
			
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
	
	
	private sealed interface Curve
	
	private object Unadjusted : Curve
	
	private abstract class SampledCurve : Curve {
		abstract fun curvatureFactor(edge: TrackEdge, gravityRatio: Double): Double
		
		private var sharpestCurvature = 0.0
		
		private var used = 0
		private val curvatures = DoubleArray(CantSampleCount)
		private val cantTangents = DoubleArray(CantSampleCount) // tan(inwardCant)
		
		private var validCant = true
		private var isBanked = false
		
		protected open val requiresFlatSamples: Boolean
			get() = false
		
		fun add(
			turn: BezierConnection,
			index: Int,
			curvature: Double,
			previousX: Double, previousZ: Double,
			headingX: Double, headingZ: Double,
		) {
			if(!validCant || !(curvature > 0)) return
			
			val normal = turn.getNormal(index.toDouble() / CurveSamples)
			if(!(normal.y >= 1e-10) || !normal.x.isFinite() || !normal.z.isFinite()) {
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
		
		fun finish(sharpestCurvature: Double): Curve {
			if(!validCant || used == 0 || (!isBanked && !requiresFlatSamples))
				return Unadjusted
			
			this.sharpestCurvature = sharpestCurvature
			return this
		}
		
		protected inline fun factorFromSamples(
			gravityRatio: Double,
			effectiveCant: (index: Int, localCant: Double) -> Double,
		): Double {
			// v^2 / r <= {lateral + g tan(cant)}, ignoring / {1 - lateral/g * tan(cant)}
			//            = lateral * {1 + g / lateral * tan(cant) <- what found here}
			var worst = 0.0
			for(index in 0 until used) {
				val capacity = 1.0 + gravityRatio * effectiveCant(index, cantTangents[index])
				if(capacity <= 0.0) return Double.POSITIVE_INFINITY
				worst = max(worst, curvatures[index] / capacity)
			}
			return worst / sharpestCurvature
		}
	}
	
	private class GroundCurve : SampledCurve() {
		private var lastRatio = Double.NaN
		private var lastFactor = 1.0
		
		override fun curvatureFactor(edge: TrackEdge, gravityRatio: Double): Double {
			if(gravityRatio == lastRatio) return lastFactor
			
			lastFactor = factorFromSamples(gravityRatio) { _, localCant -> localCant }
			lastRatio = gravityRatio
			return lastFactor
		}
	}
	
	private class SublevelCurve : SampledCurve() {
		private var localUp: Vector3d? = null
		private var localUpTick = Long.MIN_VALUE
		
		private var lastGravityRatio = Double.NaN
		private var lastFactor = 1.0
		
		private val inwardX = DoubleArray(CantSampleCount)
		private val inwardZ = DoubleArray(CantSampleCount)
		
		override val requiresFlatSamples: Boolean
			get() = true
		
		override fun add(index: Int, curvature: Double, inwardX: Double, inwardZ: Double, cantTangent: Double) {
			super.add(index, curvature, inwardX, inwardZ, cantTangent)
			this.inwardX[index] = inwardX
			this.inwardZ[index] = inwardZ
		}
		
		override fun curvatureFactor(edge: TrackEdge, gravityRatio: Double): Double {
			val previousUp = localUp
			val up = getLocalUp(edge) ?: return 1.0
			
			if(previousUp == up && lastGravityRatio == gravityRatio)
				return lastFactor
			
			//    tan(tilt) = -inward(= inwardX/Z dot up) / up.y
			// => tan(cant + sublevel tilt) = {tan(cant) + tan(tilt)} / {1 - tan(cant) * tan(tilt)}
			//                              = {tc - in/y} / {1 + tc * in/y} = {tc * y - in} / {y + tc * in}
			val factor = factorFromSamples(gravityRatio) { index, localCant ->
				val inward = up.x * inwardX[index] + up.z * inwardZ[index]
				val normalUp = up.y + localCant * inward
				if(normalUp <= 1e-6) return 1.0
				(localCant * up.y - inward) / normalUp
			}
			
			lastGravityRatio = gravityRatio
			lastFactor = factor
			return factor
		}
		
		private fun getLocalUp(edge: TrackEdge): Vector3d? {
			val location = edge.node1.location
			val level = ServerLifecycleHooks.getCurrentServer()?.getLevel(location.dimension)
				?: return null
			val tick = level.gameTime
			if(tick == localUpTick) return localUp
			
			val host = hostIdOf(location) ?: return null
			if(host != hostIdOf(edge.node2.location)) return null
			val pose = RailSeams.serverPoseOf(location) ?: return null
			
			val gravity = DimensionPhysicsData.getGravity(level)
			val magnitude = gravity.length()
			if(magnitude <= 1e-6) return null
			
			val up = pose.orientation().transformInverse(gravity, localUp ?: Vector3d())
			up.mul(-1.0 / magnitude)
			localUp = up
			localUpTick = tick
			return up
		}
	}
}
