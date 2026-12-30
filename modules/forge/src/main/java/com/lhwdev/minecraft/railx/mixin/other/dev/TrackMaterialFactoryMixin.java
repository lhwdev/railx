package com.lhwdev.minecraft.railx.mixin.other.dev;


import com.simibubi.create.content.trains.track.TrackMaterial;
import com.simibubi.create.content.trains.track.TrackMaterialFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


// Some mod crashes on dev run like :runClient.
@Mixin(value = TrackMaterialFactory.class, remap = false)
public abstract class TrackMaterialFactoryMixin {
	@Shadow
	private TrackMaterial.TrackModelHolder modelHolder;
	
	@Shadow
	public abstract TrackMaterialFactory defaultModels();
	
	@Inject(method = "build", at = @At("HEAD"))
	private void ensureDefaultModels(CallbackInfoReturnable<TrackMaterial> cir) {
		if(modelHolder == null) {
			defaultModels();
		}
	}
}
