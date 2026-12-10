package com.lhwdev.minecraft.railx.mixin.compat.loconautics.carriageTilt;

import com.lhwdev.minecraft.railx.RailXConfig;
import com.lhwdev.minecraft.railx.flexiTrack.FlexiDirection;
import com.lhwdev.minecraft.railx.flexiTrack.rotate.RotationUtils;
import com.lycoris.loconautics.trainphysics.visual.BogeyRailPoints;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;


@Mixin(value = BogeyRailPoints.class, remap = false)
public abstract class BogeyRailPointsMixin {
	@ModifyVariable(method = "railUp", at = @At("STORE"), index = 1)
	private static Vec3 modifyRailUp(Vec3 up, TravellingPoint point) {
		if(RailXConfig.Server.Value.getCommon().getCarriageTilt().isFalse()) return up;
		
		FlexiDirection direction = RotationUtils.getDirection(point, null);
		if(direction.isFlat()) return up;
		
		Vec3 normal = direction.getNormal();
		return point.upsideDown ? normal.reverse() : normal;
	}
}
