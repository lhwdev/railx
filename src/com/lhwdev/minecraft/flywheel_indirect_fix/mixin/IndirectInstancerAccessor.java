package com.lhwdev.minecraft.flywheel_indirect_fix.mixin;

import dev.engine_room.flywheel.backend.engine.indirect.IndirectInstancer;
import dev.engine_room.flywheel.backend.util.AtomicBitSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;


@Mixin(IndirectInstancer.class)
public interface IndirectInstancerAccessor {
	@Accessor("mergeablePages")
	AtomicBitSet flywheel_indirect_fix$getMergeablePages();
}
