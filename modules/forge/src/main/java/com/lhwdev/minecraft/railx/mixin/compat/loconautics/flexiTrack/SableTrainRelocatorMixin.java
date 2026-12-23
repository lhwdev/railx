package com.lhwdev.minecraft.railx.mixin.compat.loconautics.flexiTrack;

import com.lhwdev.minecraft.railx.middleTrack.MiddleTrackOutline;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.lycoris.loconautics.content.relocator.SableTrainRelocator;
import com.simibubi.create.content.trains.track.TrackBlockOutline;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(value = SableTrainRelocator.class, remap = false)
public class SableTrainRelocatorMixin {
	@ModifyExpressionValue(method = "pickUnderCursor", at = @At(value = "FIELD", target = "Lcom/simibubi/create" +
		"/content/trains/track/TrackBlockOutline;" +
		"result:Lcom/simibubi/create/content/trains/track/TrackBlockOutline$BezierPointSelection;",
		opcode = Opcodes.GETSTATIC))
	private static TrackBlockOutline.BezierPointSelection railx$pickMiddleCurve(
		TrackBlockOutline.BezierPointSelection original,
		Minecraft mc
	) {
		if(original != null) return original;
		if(mc.level == null) return null;
		
		var pick = MiddleTrackOutline.INSTANCE.getResult();
		if(pick == null) return null;
		
		return pick.resolveToCreatePointSelection(mc.level);
	}
}
