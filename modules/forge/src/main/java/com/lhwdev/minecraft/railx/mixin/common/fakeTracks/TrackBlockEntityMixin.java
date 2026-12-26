package com.lhwdev.minecraft.railx.mixin.common.fakeTracks;

import com.lhwdev.minecraft.railx.RailXConfig;
import com.lhwdev.minecraft.railx.common.fakeTracks.FakeTracks;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;


@Mixin(TrackBlockEntity.class)
public abstract class TrackBlockEntityMixin extends SmartBlockEntity {
	public TrackBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {super(type, pos, state);}
	
	@Inject(method = "<init>", at = @At("RETURN"))
	void afterInitialize(CallbackInfo ci) {
		var commonConfig = RailXConfig.Server.Value.getCommon();
		
		var tickRate = commonConfig.getFakeTracksManageTickRate().getAsInt();
		if(tickRate != 0) setLazyTickRate(tickRate);
		
		if(commonConfig.getFakeTracksRandomizeTick().isTrue()) {
			lazyTickCounter += FakeTracks.INSTANCE.getRandomizedTickSource().nextInt(20);
		}
	}
	
	@Inject(method = "manageFakeTracksAlong", at = @At("HEAD"), cancellable = true)
	void manageFakeTracksAlong(BezierConnection bc, boolean remove, CallbackInfo ci) {
		var config = RailXConfig.Server.Value.getCommon();
		if(config.getOptimizeFakeTracks().isFalse() && config.getNoFakeTracks().isFalse()) return;
		
		FakeTracks.INSTANCE.manageFakeTracksFor(Objects.requireNonNull(level), bc, remove);
		ci.cancel();
	}
}
