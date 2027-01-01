package com.lhwdev.minecraft.railx.registry

import net.createmod.ponder.api.registration.PonderTagRegistrationHelper
import net.minecraft.resources.ResourceLocation


object AllPonderTags {
	fun register(helper: PonderTagRegistrationHelper<ResourceLocation>) {
		// Flexi track blocks are registered without an item form; adding AllBlocks.FlexiTrack
		// to AllCreatePonderTags.TRAIN_RELATED adds a blank slot to PonderTagScreen.
		// Create's normal track is already in TRAIN_RELATED.
	}
}
