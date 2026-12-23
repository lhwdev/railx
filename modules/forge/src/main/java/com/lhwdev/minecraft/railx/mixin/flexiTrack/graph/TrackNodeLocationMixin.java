package com.lhwdev.minecraft.railx.mixin.flexiTrack.graph;


import com.lhwdev.minecraft.railx.flexiTrack.graph.ITrackNodeLocation;
import com.lhwdev.minecraft.railx.flexiTrack.graph.TrackNodeLocationDelta;
import com.simibubi.create.content.trains.graph.DimensionPalette;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Objects;


/**
 * Probably the most important part of flexiTrak. This allows fractional offset of each graph TrackNode. Without this,
 * track blocks and curves may seem flexibly rotated but train will move differently.
 * <p>
 * It simply saves offset to {@link TrackNodeLocationDelta}, allowing more precision.
 * {@link TrackNodeLocation#getLocation()} will now return more precise location: for detail, see
 * {@link TrackNodeLocationDelta}.
 *
 * @see TrackNodeLocationDelta
 */
@SuppressWarnings("DataFlowIssue")
@Mixin(TrackNodeLocation.class)
public abstract class TrackNodeLocationMixin extends Vec3i implements ITrackNodeLocation {
	public TrackNodeLocationMixin(int x, int y, int z) {super(x, y, z);}
	
	@Shadow
	public abstract Vec3 getLocation();
	
	@Shadow public int yOffsetPixels;
	
	@Unique
	private TrackNodeLocationDelta railx$location;
	
	
	@ModifyVariable(method = "<init>(DDD)V", at = @At("HEAD"), index = 3, argsOnly = true)
	private static double offsetYOnInit(double y) {
		return y + (1.0 / 64.0) / TrackNodeLocationDelta.VScale;
	}
	
	@Inject(method = "<init>(DDD)V", at = @At("RETURN"))
	void onInit(double x, double y, double z, CallbackInfo ci) {
		var relative = TrackNodeLocationDelta.ofRelative((TrackNodeLocation) (Object) this, x, y, z);
		var location = railx$canonicalize(relative);
		if(location != null) {
			var asYOffset = location.asYOffset();
			if(asYOffset != -1) yOffsetPixels = asYOffset;
			else railx$location = location;
		}
	}
	
	@Unique
	private TrackNodeLocationDelta railx$canonicalize(TrackNodeLocationDelta relative) {
		if(relative == null) return null;
		
		int steps = TrackNodeLocationDelta.HScale;
		int shiftX = Math.floorDiv(relative.x + steps / 2, steps);
		int shiftZ = Math.floorDiv(relative.z + steps / 2, steps);
		
		if(shiftX != 0) setX(getX() + shiftX);
		if(shiftZ != 0) setZ(getZ() + shiftZ);
		return relative.rebaseToDelta((TrackNodeLocation) (Object) this, shiftX, shiftZ);
	}
	
	
	@Inject(method = "getLocation", at = @At("HEAD"), cancellable = true)
	void onGetLocation(CallbackInfoReturnable<Vec3> cir) {
		if(railx$location != null) cir.setReturnValue(railx$location.getLocation());
	}
	
	
	@Override
	public @Nullable Vec3 railx$getVecLocation() {
		TrackNodeLocationDelta location = railx$location;
		if(location == null) return null;
		return location.getLocation();
	}
	
	@Override
	public void railx$setVecLocation(@Nullable Vec3 value) {
		if(value == null) {
			railx$location = null;
		} else {
			TrackNodeLocationDelta relative = TrackNodeLocationDelta.ofRelative(
				(TrackNodeLocation) (Object) this,
				value
			);
			railx$location = railx$canonicalize(relative);
		}
	}
	
	@Inject(method = "equalsIgnoreDim", at = @At("RETURN"), cancellable = true)
	void onEqualsIgnoreDim(Object other, CallbackInfoReturnable<Boolean> cir) {
		if(!cir.getReturnValue()) return;
		if(other instanceof TrackNodeLocation node) {
			TrackNodeLocationDelta otherDelta = ((TrackNodeLocationMixin) (Object) node).railx$location;
			cir.setReturnValue(Objects.equals(railx$location, otherDelta));
		}
	}
	
	@Unique
	@Override
	public @NotNull String toString() {
		Vec3 location = getLocation();
		return "TrackNodeLocation(x=" + location.x + ", y=" + location.y + ", z=" + location.z + ")";
	}
	
	
	@Inject(method = "write", at = @At("RETURN"))
	void onWrite(DimensionPalette dimensions, CallbackInfoReturnable<CompoundTag> cir) {
		TrackNodeLocationDelta location = railx$location;
		if(location != null) {
			cir.getReturnValue().put("railx:D", location.write());
		}
	}
	
	@Inject(method = "send", at = @At("RETURN"))
	void onSend(FriendlyByteBuf buffer, DimensionPalette dimensions, CallbackInfo ci) {
		TrackNodeLocationDelta location = railx$location;
		if(location == null) {
			buffer.writeBytes(TrackNodeLocationDelta.DefaultAsBytes);
		} else {
			location.send(buffer);
		}
	}
	
	
	@Inject(method = "read", at = @At("RETURN"))
	private static void onRead(
		CompoundTag tag,
		DimensionPalette dimensions,
		CallbackInfoReturnable<TrackNodeLocation> cir
	) {
		var node = cir.getReturnValue();
		var self = (TrackNodeLocationMixin) (Object) node;
		if(tag.get("railx:D") instanceof ByteArrayTag delta) {
			var relative = TrackNodeLocationDelta.read(node, delta);
			self.railx$location = self.railx$canonicalize(relative);
		}
	}
	
	@Inject(method = "receive", at = @At("RETURN"))
	private static void onReceive(
		FriendlyByteBuf buffer,
		DimensionPalette dimensions,
		CallbackInfoReturnable<TrackNodeLocation> cir
	) {
		var node = cir.getReturnValue();
		var self = (TrackNodeLocationMixin) (Object) node;
		self.railx$location = TrackNodeLocationDelta.receive(node, buffer);
	}
}
