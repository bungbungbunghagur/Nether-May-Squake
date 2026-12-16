package com.offhandparry.mixin;

import com.offhandparry.client.OffhandParryClient;
import dev.ultramovement.client.MaceClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Freeze frame on a successful parry: the client stops ticking (movement, entities, animations)
 * while rendering keeps going, so the hit reads as a short hit-stop.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Shadow
	@Final
	private MouseHandler mouseHandler;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void offhandparry$freezeFrame(CallbackInfo ci) {
		if (MaceClient.isFreezeFrameActive()) {
			// The world is frozen, but the camera still turns: the turn made during this hit-stop
			// is what aims the wind burst that follows it.
			Minecraft self = (Minecraft) (Object) this;
			if (self.player != null && self.screen == null) {
				((MouseHandlerAccessor) mouseHandler).offhandparry$turnPlayer(1.0D);
			}
			ci.cancel();
			return;
		}

		if (OffhandParryClient.isFreezeFrameActive()) {
			ci.cancel();
		}
	}
}
