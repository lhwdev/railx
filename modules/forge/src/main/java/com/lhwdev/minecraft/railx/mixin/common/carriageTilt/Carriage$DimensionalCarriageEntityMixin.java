package com.lhwdev.minecraft.railx.mixin.common.carriageTilt;

import com.lhwdev.minecraft.railx.RailXConfig;
import com.lhwdev.minecraft.railx.common.carriageTilt.CantCarriageTilt;
import com.lhwdev.minecraft.railx.common.carriageTilt.DimensionalCarriageEntityWithTilt;
import com.lhwdev.minecraft.railx.common.carriageTilt.OrientedContraptionEntityWithRoll;
import com.lhwdev.minecraft.railx.flexiTrack.FlexiDirection;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@SuppressWarnings("DataFlowIssue")
@Mixin(Carriage.DimensionalCarriageEntity.class)
public class Carriage$DimensionalCarriageEntityMixin implements DimensionalCarriageEntityWithTilt {
	@Unique
	private Couple<@Nullable FlexiDirection> railx$tilt;
	
	@Override
	public @NotNull Couple<@Nullable FlexiDirection> getRailx$tilt() {
		return railx$tilt;
	}
	
	
	@Inject(method = "<init>", at = @At("RETURN"))
	void onInitialize(Carriage this$0, CallbackInfo ci) {
		railx$tilt = Couple.create(null, null);
	}
	
	@Inject(method = "write", at = @At("RETURN"))
	void onWrite(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
		if(RailXConfig.Server.Value.getCommon().getCarriageTilt().isFalse()) return;
		CompoundTag tag = cir.getReturnValue();
		
		FlexiDirection first = railx$tilt.getFirst();
		FlexiDirection second = railx$tilt.getSecond();
		//noinspection ConstantValue
		if(first != null && second != null) {
			var tiltTag = new ListTag();
			tiltTag.add(first.write());
			tiltTag.add(second.write());
			tag.put("railx:Tilt", tiltTag);
		}
	}
	
	@Inject(method = "read", at = @At("RETURN"))
	void onRead(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
		if(RailXConfig.Server.Value.getCommon().getCarriageTilt().isFalse()) return;
		
		var directions = tag.getList("railx:Tilt", Tag.TAG_COMPOUND);
		if(directions.size() == 2) {
			railx$tilt.setFirst(FlexiDirection.Companion.read(directions.getCompound(0)));
			railx$tilt.setSecond(FlexiDirection.Companion.read(directions.getCompound(1)));
			return;
		}
		
		var angles = tag.getList("railx:Tilt", Tag.TAG_DOUBLE);
		if(angles.size() == 2) {
			railx$tilt.setFirst(CantCarriageTilt.fromLegacyRollDegrees(angles.getDouble(0)));
			railx$tilt.setSecond(CantCarriageTilt.fromLegacyRollDegrees(angles.getDouble(1)));
		}
	}
	
	
	@Inject(method = "alignEntity", at = @At("HEAD"))
	void beforeAlignEntity(CarriageContraptionEntity entity, CallbackInfo ci) {
		var entityWithRoll = (OrientedContraptionEntityWithRoll) entity;
		entityWithRoll.setRailx$prevRoll(entityWithRoll.getRailx$roll());
		
		float roll = 0f;
		if(RailXConfig.Server.Value.getCommon().getCarriageTilt().isTrue()) {
			roll = CantCarriageTilt.calculateRollDegrees(railx$tilt.getFirst(), railx$tilt.getSecond());
		}
		entityWithRoll.setRailx$roll(roll);
		
		if(entity.firstPositionUpdate) {
			entityWithRoll.setRailx$prevRoll(roll);
		}
	}
}
