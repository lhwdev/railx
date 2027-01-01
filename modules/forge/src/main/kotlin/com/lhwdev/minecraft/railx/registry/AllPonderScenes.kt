package com.lhwdev.minecraft.railx.registry

import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper
import net.minecraft.resources.ResourceLocation


object AllPonderScenes {
	fun register(helper: PonderSceneRegistrationHelper<ResourceLocation>) {
		// Flexi track blocks are registered without an item form; registering them as Ponder
		// components adds blank slots to PonderIndexScreen that crash PonderUI.of(ItemStack)
		// when clicked. Their normal track items already have Create's track Ponder scenes.
	}
}
