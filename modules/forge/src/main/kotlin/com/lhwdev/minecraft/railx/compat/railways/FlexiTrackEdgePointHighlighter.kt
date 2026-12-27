package com.lhwdev.minecraft.railx.compat.railways


import com.lhwdev.minecraft.railx.flexiTrack.FlexiTrackBlock
import com.lhwdev.minecraft.railx.flexiTrack.FlexiTrackBlockEntity
import com.mojang.blaze3d.vertex.PoseStack
import com.simibubi.create.content.trains.track.TrackRenderer
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour
import net.createmod.catnip.outliner.AABBOutline
import net.createmod.catnip.outliner.Outline
import net.createmod.catnip.outliner.Outliner
import net.createmod.catnip.render.SuperRenderTypeBuffer
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Vector3f
import kotlin.math.PI


object FlexiTrackEdgePointHighlighter {
	private val LocalTrackBox = AABB(-0.5, 0.0, -0.5, 0.5, 0.375, 0.5)
	private val LocalTrackBoxCenter = Vector3f(0f, 0.1875f, 0f)
	
	data class Result(val params: Outline.OutlineParams, val center: Vec3)
	
	private data class FlexiOutlineKey(val base: Any)
	
	@JvmStatic
	fun showTrackBox(outliner: Outliner, key: Any, targeting: TrackTargetingBehaviour<*>): Result? {
		val world = targeting.world
		val pos = targeting.globalPosition
		val be = world.getBlockEntity(pos) as? FlexiTrackBlockEntity ?: return null
		val bezierPoint = targeting.targetBezier
		
		val ms = Matrix4f()
		if(bezierPoint != null) {
			val bc = be.connections[bezierPoint.curveTarget] ?: return null
			val t = bc.getSegmentT(bezierPoint.segment + 1).toDouble()
			val tPre = bc.getSegmentT(bezierPoint.segment).toDouble()
			val tPost = bc.getSegmentT((bezierPoint.segment + 2).coerceAtMost(bc.segmentCount)).toDouble()
			
			val offset = bc.getPosition(t)
			val normal = bc.getNormal(t)
			val diff = bc.getPosition(tPost)
				.subtract(bc.getPosition(tPre))
				.normalize()
			val angles = TrackRenderer.getModelAngles(normal, diff)
			
			ms.translate(offset.x.toFloat(), offset.y.toFloat(), offset.z.toFloat())
			ms.translate(0f, 4f / 16f, 0f)
			ms.rotateY(angles.y.toFloat())
			ms.rotateX(angles.x.toFloat())
			ms.rotateZ((angles.z - PI / 2).toFloat())
			ms.translate(0f, -4f / 16f, 0f)
		} else {
			val state = world.getBlockState(pos)
			val track = state.block as? FlexiTrackBlock ?: return null
			val direction = targeting.targetDirection
			val axis = be.shape.axis1.tangent
			val diff = axis.scale(direction.step.toDouble()).normalize()
			val normal = track.getUpNormal(world, pos, state)
			val angles = TrackRenderer.getModelAngles(normal, diff)
			val basePos = Vec3.atBottomCenterOf(pos)
			
			ms.translate(basePos.x.toFloat(), basePos.y.toFloat(), basePos.z.toFloat())
			ms.translate(0f, 0.5f, 0f)
			ms.rotateY(angles.y.toFloat())
			ms.rotateX(angles.x.toFloat())
			ms.rotateZ((angles.z - PI / 2).toFloat())
			ms.translate(0f, -0.5f, 0f)
			
			if(axis.y != 0.0) {
				ms.translate(0f, 7f / 16f, direction.step * 2.5f / 16f)
			}
			
			if(be.isTilted) {
				var yOffset = 0.0
				for(bc in be.connections.values) {
					yOffset += bc.starts.first.y - pos.y
				}
				val tiltRadians = Math.toRadians(-direction.step * be.tilt.smoothingAngle.get()).toFloat()
				ms.translate(0f, 0.5f, 0f)
				ms.rotateX(tiltRadians)
				ms.translate(0f, -0.5f, 0f)
				ms.translate(0f, (yOffset / 2.0).toFloat(), 0f)
			}
		}
		
		val worldCenter = ms.transformPosition(Vector3f(LocalTrackBoxCenter))
		val center = Vec3(worldCenter.x.toDouble(), worldCenter.y.toDouble(), worldCenter.z.toDouble())
		val params = outliner.showOutline(FlexiOutlineKey(key), TransformedAABBOutline(LocalTrackBox, ms))
		return Result(params, center)
	}
	
	private class TransformedAABBOutline(bb: AABB, private val transform: Matrix4f) : AABBOutline(bb) {
		override fun render(ms: PoseStack, buffer: SuperRenderTypeBuffer, camera: Vec3, pt: Float) {
			ms.pushPose()
			ms.translate(-camera.x, -camera.y, -camera.z)
			ms.mulPose(transform)
			super.render(ms, buffer, Vec3.ZERO, pt)
			ms.popPose()
		}
	}
}
