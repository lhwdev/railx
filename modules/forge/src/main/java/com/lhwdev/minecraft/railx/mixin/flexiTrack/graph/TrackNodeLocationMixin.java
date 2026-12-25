package com.lhwdev.minecraft.railx.mixin.flexiTrack.graph;


import com.lhwdev.minecraft.railx.flexiTrack.graph.ITrackNodeLocation;
import com.lhwdev.minecraft.railx.flexiTrack.graph.TrackNodeLocationDelta;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.trains.graph.DimensionPalette;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;


/*
 * IMPORTANT NOTE: In previous save, `TrackNodeLocation(0, 0.25, 0) would yield `delta = null, yOffsetPixels = 4`.
 * Code should not assume that `yOffsetPixels` is solely used for smoothing, as node for flexiTrak would be accidentally
 * considered smoothed.
 */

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
	
	@Shadow
	public int yOffsetPixels;
	
	
	@Unique
	private static final String railx$DeltaKey = "railx:D";
	
	@Unique
	private TrackNodeLocationDelta railx$delta;
	
	
	@ModifyVariable(method = "<init>(DDD)V", at = @At("HEAD"), index = 3, argsOnly = true)
	private static double offsetYOnInit(double y) {
		return y + TrackNodeLocationDelta.YBias;
	}
	
	@Inject(method = "<init>(DDD)V", at = @At("RETURN"))
	void onInit(double x, double y, double z, CallbackInfo ci) {
		var relative = TrackNodeLocationDelta.Relative.from((TrackNodeLocation) (Object) this, x, y, z);
		railx$setLocation(relative);
	}
	
	@Unique
	public void railx$setLocation(TrackNodeLocationDelta.Relative relative) {
		if(relative == null) {
			railx$delta = null;
			return;
		}
		
		var self = (TrackNodeLocation) (Object) this;
		int shiftX = relative.getShiftX();
		int shiftY = relative.getShiftY();
		int shiftZ = relative.getShiftZ();
		
		if(shiftX != 0) setX(getX() + shiftX);
		if(shiftY != 0) {
			setY(getY() + shiftY);
			if(yOffsetPixels != 0) {
				int newOffset = yOffsetPixels - shiftY * (16 / 2); // shiftY += 2 <=> BlockPos.offset(0, 1, 0)
				if(newOffset == 0) relative = relative.withY(self, 0);
				yOffsetPixels = newOffset;
				
			}
		}
		if(shiftZ != 0) setZ(getZ() + shiftZ);
		
		railx$delta = relative.canonicalize(self);
	}
	
	@Override
	public void railx$clearDelta() {
		railx$delta = null;
		yOffsetPixels = 0;
	}
	
	@Inject(method = "getLocation", at = @At("HEAD"), cancellable = true)
	void onGetLocation(CallbackInfoReturnable<Vec3> cir) {
		TrackNodeLocationDelta delta = railx$delta;
		if(delta != null) cir.setReturnValue(delta.resolve(getY(), yOffsetPixels));
	}
	
	
	@ModifyExpressionValue(method = "allAdjacent", at = @At(value = "FIELD", target = "Lcom/simibubi/create/content" +
		"/trains/graph/TrackNodeLocation;yOffsetPixels:I", opcode = Opcodes.GETFIELD))
	private int ignorePixelOffsetInAllAdjacent(int original) {
		// Not likely happen, but just guard against addons.
		if(original < 0 || original > 15) return original;
		return 0;
	}
	
	/**
	 * Specifically covers the case where flexible tracks has steep gradient, so that its lower endpoint node has `y <
	 * 0.875`.
	 */
	@Inject(method = "allAdjacent", at = @At("RETURN"))
	private void onAllAdjacent(CallbackInfoReturnable<Collection<BlockPos>> cir, @Local(index = 2) Vec3 vec) {
		Collection<BlockPos> result = cir.getReturnValue();
		
		double UpperStep = 0.5;
		double Step = 1 / 8.0;
		
		int upperY = Mth.floor(vec.y + UpperStep);
		if(upperY <= Mth.floor(vec.y + Step)) return;
		
		int minX = Mth.floor(vec.x - Step);
		int maxX = Mth.floor(vec.x + Step);
		int minZ = Mth.floor(vec.z - Step);
		int maxZ = Mth.floor(vec.z + Step);
		for(int x = minX; x <= maxX; x++) {
			for(int z = minZ; z <= maxZ; z++) {
				result.add(new BlockPos(x, upperY, z));
			}
		}
	}
	
	
	@Unique
	private long railx$getNodeY() {
		return TrackNodeLocationDelta.getNodeY(railx$delta, getY(), yOffsetPixels);
	}
	
	@Unique
	private int railx$getFraction(int pixels) {
		return TrackNodeLocationDelta.getFraction(railx$delta, getY(), pixels);
	}
	
	/** Handles yOffsetPixels outside 0..15. */
	@ModifyExpressionValue(method = "equalsIgnoreDim", at = @At(value = "INVOKE", target = "Lnet/minecraft/core" +
		"/Vec3i;equals(Ljava/lang/Object;)Z"))
	private boolean compareBase(boolean original, Object pOther) {
		if(!(pOther instanceof TrackNodeLocation node)) return original;
		if(original || (getX() == node.getX() && getZ() == node.getZ() && getY() != node.getY())) {
			var other = (TrackNodeLocationMixin) (Object) node;
			return railx$getNodeY() == other.railx$getNodeY();
		}
		return false;
	}
	
	@ModifyExpressionValue(method = "equalsIgnoreDim", at = @At(value = "FIELD", target = "Lcom/simibubi/create" +
		"/content/trains/graph/TrackNodeLocation;yOffsetPixels:I", ordinal = 0, opcode = Opcodes.GETFIELD))
	private int getOtherFraction(int original, Object pOther) {
		return ((TrackNodeLocationMixin) pOther).railx$getFraction(original);
	}
	
	@ModifyExpressionValue(method = "equalsIgnoreDim", at = @At(value = "FIELD", target = "Lcom/simibubi/create" +
		"/content/trains/graph/TrackNodeLocation;yOffsetPixels:I", ordinal = 1, opcode = Opcodes.GETFIELD))
	private int getSelfFraction(int original) {
		return railx$getFraction(original);
	}
	
	@ModifyExpressionValue(method = "hashCode", at = @At(value = "FIELD", target = "Lcom/simibubi/create/content" +
		"/trains/graph/TrackNodeLocation;yOffsetPixels:I", opcode = Opcodes.GETFIELD))
	private int hashFraction(int original) {
		return railx$getFraction(original);
	}
	
	@ModifyExpressionValue(method = "hashCode", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content" +
		"/trains/graph/TrackNodeLocation;getY()I"))
	private int hashBaseY(int original) {
		return original + ((int) railx$getNodeY() - getY());
	}
	
	
	@Unique
	@Override
	public @NotNull String toString() {
		Vec3 location = getLocation();
		return "TrackNodeLocation(x=" + location.x + ", y=" + location.y + ", z=" + location.z + ")";
	}
	
	
	@Inject(method = "write", at = @At("RETURN"))
	void onWrite(DimensionPalette dimensions, CallbackInfoReturnable<CompoundTag> cir) {
		CompoundTag tag = cir.getReturnValue();
		if(railx$delta != null) {
			tag.put(railx$DeltaKey, railx$delta.write(yOffsetPixels));
		}
	}
	
	@Inject(method = "send", at = @At("RETURN"))
	void onSend(FriendlyByteBuf buffer, DimensionPalette dimensions, CallbackInfo ci) {
		TrackNodeLocationDelta.send(buffer, railx$delta);
	}
	
	@Inject(method = "read", at = @At("RETURN"))
	private static void onRead(
		CompoundTag tag,
		DimensionPalette dimensions,
		CallbackInfoReturnable<TrackNodeLocation> cir
	) {
		Tag deltaTag = tag.get(railx$DeltaKey);
		if(deltaTag == null) return;
		
		var node = cir.getReturnValue();
		var self = (TrackNodeLocationMixin) (Object) node;
		
		var relative = TrackNodeLocationDelta.readAndMutate(node, deltaTag);
		self.railx$setLocation(relative);
	}
	
	@Inject(method = "receive", at = @At("RETURN"))
	private static void onReceive(
		FriendlyByteBuf buffer,
		DimensionPalette dimensions,
		CallbackInfoReturnable<TrackNodeLocation> cir
	) {
		var node = cir.getReturnValue();
		var self = (TrackNodeLocationMixin) (Object) node;
		self.railx$delta = TrackNodeLocationDelta.receive(node, buffer);
	}
}
