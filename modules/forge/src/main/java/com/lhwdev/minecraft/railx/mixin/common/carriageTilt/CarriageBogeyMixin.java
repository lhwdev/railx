package com.lhwdev.minecraft.railx.mixin.common.carriageTilt;

import com.lhwdev.minecraft.railx.common.carriageTilt.CantCarriageTilt;
import com.lhwdev.minecraft.railx.common.carriageTilt.CarriageBogeyWithRoll;
import com.lhwdev.minecraft.railx.flexiTrack.FlexiDirection;
import com.lhwdev.minecraft.railx.flexiTrack.rotate.RotationUtils;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageBogey;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.TrackGraph;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(CarriageBogey.class)
public abstract class CarriageBogeyMixin implements CarriageBogeyWithRoll {
	
	@Shadow
	public abstract ResourceKey<Level> getDimension();
	
	@Shadow
	public abstract TravellingPoint leading();
	
	@Shadow
	public abstract TravellingPoint trailing();
	
	@Shadow public Carriage carriage;
	@Shadow LerpedFloat yaw;
	@Shadow LerpedFloat pitch;
	
	
	@Unique LerpedFloat railx$roll;
	
	
	@Override
	public @NotNull LerpedFloat getRailx$roll() {
		return railx$roll;
	}
	
	
	@Inject(method = "<init>(Lcom/simibubi/create/content/trains/bogey/AbstractBogeyBlock;" +
		"ZLnet/minecraft/nbt/CompoundTag;Lcom/simibubi/create/content/trains/entity/TravellingPoint;" +
		"Lcom/simibubi/create/content/trains/entity/TravellingPoint;)V", at = @At("RETURN"))
	void onInitialize(CallbackInfo ci) {
		railx$roll = LerpedFloat.angular();
	}
	
	@Inject(method = "updateAngles", at = @At("RETURN"))
	void updateAngles(CarriageContraptionEntity entity, double distanceMoved, CallbackInfo ci) {
		float bogeyRoll = 0;
		
		if(!carriage.train.derailed && entity.level().dimension().equals(getDimension())) {
			TrackGraph graph = carriage.train.graph;
			FlexiDirection leadingDirection = RotationUtils.getDirection(leading(), graph);
			FlexiDirection trailingDirection = RotationUtils.getDirection(trailing(), graph);
			
			bogeyRoll = CantCarriageTilt.calculateBogeyRollDegrees(
				leadingDirection,
				trailingDirection,
				yaw.getValue(),
				pitch.getValue()
			);
		}
		
		railx$roll.setValue(bogeyRoll);
	}
}
