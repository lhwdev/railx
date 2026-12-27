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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;


@Mixin(TrackBlockEntity.class)
public abstract class TrackBlockEntityMixin extends SmartBlockEntity {
	@Unique
	private boolean railx$deferLazyTick;
	
	public TrackBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {super(type, pos, state);}
	
	@Inject(method = "<init>", at = @At("RETURN"))
	void afterCtor(CallbackInfo ci) {
		var commonConfig = RailXConfig.Server.Value.getCommon();
		
		var tickRate = commonConfig.getFakeTracksManageTickRate().getAsInt();
		if(tickRate != 0) setLazyTickRate(tickRate);
		
		var randomizeTick = commonConfig.getFakeTracksDeferTick().getAsInt();
		if(randomizeTick > 0) {
			var bound = Math.min(randomizeTick, tickRate);
			if(bound < Integer.MAX_VALUE) bound++;
			lazyTickCounter = FakeTracks.INSTANCE.getRandomizedTickSource().nextInt(bound);
		}
	}
	
	@Inject(method = "initialize", at = @At("HEAD"))
	void beforeInitialize(CallbackInfo ci) {
		if(RailXConfig.Server.Value.getCommon().getFakeTracksDeferTick().getAsInt() > 0) {
			railx$deferLazyTick = true;
		}
	}
	
	@Inject(method = "initialize", at = @At("RETURN"))
	void finishInitialize(CallbackInfo ci) {
		railx$deferLazyTick = false;
	}
	
	@Inject(method = "lazyTick", at = @At("HEAD"), cancellable = true)
	void deferLazyTick(CallbackInfo ci) {
		if(railx$deferLazyTick) {
			railx$deferLazyTick = false;
			ci.cancel();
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
