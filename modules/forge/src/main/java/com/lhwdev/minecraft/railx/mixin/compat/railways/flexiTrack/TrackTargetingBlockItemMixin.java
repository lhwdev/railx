package com.lhwdev.minecraft.railx.mixin.compat.railways.flexiTrack;

import com.lhwdev.minecraft.railx.flexiTrack.FlexiBlockState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import com.simibubi.create.content.trains.track.TrackTargetingBlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(value = TrackTargetingBlockItem.class, priority = 1100)
public class TrackTargetingBlockItemMixin {
	/**
	 * Mixins into already mixin-ed injector.
	 * <p>
	 * See {@link com.railwayteam.railways.mixin.MixinTrackTargetingBlockItem}.checkGraphLocation.
	 */
	@SuppressWarnings({"UnresolvedMixinReference", "MixinAnnotationTarget"})
	@WrapOperation(method = "{1}(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;" +
		"ZLcom/simibubi/create/content/trains/track/BezierTrackPointLocation;" +
		"Lcom/simibubi/create/content/trains/graph/EdgePointType;Ljava/util/function/BiConsumer;" +
		"Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V", at = @At(value = "INVOKE", target =
		"Lnet/minecraft/world/level/block/state/BlockState;getValue" +
			"(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;"), remap = false,
		require = 0)
	private static Comparable<?> allowFlexiShape_checkGraphLocation(
		BlockState state,
		Property<?> property,
		Operation<Comparable<?>> original
	) {
		Comparable<?> result;
		var shape = original.call(state, property);
		if(state instanceof FlexiBlockState && property == TrackBlock.SHAPE && shape == TrackShape.NONE) {
			result = TrackShape.XO;
		} else {
			result = shape;
		}
		return result;
	}
}
