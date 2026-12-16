package com.offhandparry.mixin;

import com.offhandparry.parry.ExplosionTelegraph;

import net.minecraft.world.entity.monster.Creeper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A swelling creeper is an attack about to land, so it is telegraphed like a mob winding up a
 * shot: once, the tick the swell starts. Letting the swell die out (the player stepping away)
 * re-arms it for the next attempt.
 */
@Mixin(Creeper.class)
public abstract class CreeperMixin {
	@Unique
	private boolean nethermaysquake$telegraphed;

	@Inject(method = "tick", at = @At("TAIL"))
	private void nethermaysquake$telegraphSwell(CallbackInfo ci) {
		Creeper self = (Creeper) (Object) this;

		if (!self.level().isClientSide() && self.isAlive() && self.getSwellDir() > 0) {
			if (!nethermaysquake$telegraphed) {
				nethermaysquake$telegraphed = true;
				ExplosionTelegraph.cue(self);
			}
			return;
		}

		nethermaysquake$telegraphed = false;
	}
}
