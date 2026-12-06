package com.offhandparry.mixin;

import com.offhandparry.client.OffhandParryClient;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Freeze frame on a successful parry: the client stops ticking (movement, entities, animations)
 * while rendering keeps going, so the hit reads as a short hit-stop.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void offhandparry$freezeFrame(CallbackInfo ci) {
		if (OffhandParryClient.isFreezeFrameActive()) {
			ci.cancel();
		}
	}
}
