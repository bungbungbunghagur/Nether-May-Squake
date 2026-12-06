package com.offhandparry.mixin;

import com.offhandparry.parry.ParryManager;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerEntityMixin {
	@Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"), cancellable = true)
	private void offhandparry$parryAttack(DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;

		if (!(self instanceof ServerPlayer player) || !ParryManager.isParrying(player)) {
			return;
		}

		// Arrows, tridents, fireballs, wind charges, shulker bullets, ...
		if (source.getDirectEntity() instanceof Projectile projectile) {
			if (ParryManager.tryDeflect(player, projectile)) {
				cir.setReturnValue(false);
			}

			return;
		}

		// Explosions are only parryable when the config option is turned on (off by default).
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			if (ParryManager.tryDeflectExplosion(player)) {
				cir.setReturnValue(false);
			}

			return;
		}

		// Melee: the attacking mob is the direct entity.

		if (source.getDirectEntity() instanceof LivingEntity attacker
				&& ParryManager.tryDeflectMelee(player, attacker, amount)) {
			cir.setReturnValue(false);
		}
	}
}
