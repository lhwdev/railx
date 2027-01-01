package com.lhwdev.minecraft.flywheel_indirect_fix.mixin;

import dev.engine_room.flywheel.backend.engine.indirect.IndirectInstancer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.atomic.AtomicInteger;


/**
 * Workaround for Flywheel 1.0.6 IndirectInstancer$InstancePage.takeFrom bug: See
 * https://github.com/Engine-Room/Flywheel/issues/329
 */
@Mixin(targets = "dev.engine_room.flywheel.backend.engine.indirect.IndirectInstancer$InstancePage")
public abstract class IndirectInstancer$InstancePageMixin {
	@Shadow @Final
	private IndirectInstancer<?> parent;
	
	@Shadow @Final
	private int pageNo;
	
	@Shadow @Final
	private AtomicInteger valid;
	
	
	@Inject(method = "takeFrom", at = @At("HEAD"), cancellable = true)
	private void guardNonMergeablePages(@Coerce Object other, CallbackInfo ci) {
		var otherPage = (IndirectInstancer$InstancePageMixin) other;
		var mergeablePages = ((IndirectInstancerAccessor) parent).flywheel_indirect_fix$getMergeablePages();
		
		if(flywheel_indirect_fix$isNotMergeable(valid.get())) {
			mergeablePages.clear(pageNo);
			ci.cancel();
			return;
		}
		
		if(flywheel_indirect_fix$isNotMergeable(otherPage.valid.get())) {
			mergeablePages.clear(otherPage.pageNo);
			ci.cancel();
		}
	}
	
	@Unique
	private static boolean flywheel_indirect_fix$isNotMergeable(int valid) {
		return valid == 0 || Integer.bitCount(valid) > 16;
	}
}
