package com.lhwdev.minecraft.railx.mixin.compat.loconautics.carriageTilt;

import com.lhwdev.minecraft.railx.RailXConfig;
import com.lhwdev.minecraft.railx.common.carriageTilt.CantCarriageTilt;
import com.lhwdev.minecraft.railx.flexiTrack.FlexiDirection;
import com.lhwdev.minecraft.railx.flexiTrack.rotate.RotationUtils;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.lycoris.loconautics.trainphysics.rail.RailCarriage;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(value = RailCarriage.class, remap = false)
public abstract class RailCarriageMixin {
	@Shadow private TrackGraph graph;
	@Shadow @Final private TravellingPoint leading;
	@Shadow @Final private TravellingPoint trailing;
	
	@Shadow
	private Vec3 homeDir(TrackEdge edge, Vec3 d) {
		throw new AssertionError();
	}
	
	@ModifyReturnValue(method = "upRef", at = @At("RETURN"))
	private Vector3d modifyUpRef(Vector3d original) {
		if(RailXConfig.Server.Value.getCommon().getCarriageTilt().isFalse()) return original;
		
		Vec3 leadingUp = railx$trackUpInHomeFrame(leading);
		Vec3 trailingUp = railx$trackUpInHomeFrame(trailing);
		Vec3 trackUp = CantCarriageTilt.calculateUp(leadingUp, trailingUp);
		if(trackUp == null) return original;
		
		return new Vector3d(trackUp.x, trackUp.y, trackUp.z);
	}
	
	@Unique
	private Vec3 railx$trackUpInHomeFrame(TravellingPoint point) {
		FlexiDirection direction = RotationUtils.getDirection(point, graph);
		
		Vec3 normal = direction.getNormal();
		return homeDir(point.edge, point.upsideDown ? normal.reverse() : normal);
	}
}
