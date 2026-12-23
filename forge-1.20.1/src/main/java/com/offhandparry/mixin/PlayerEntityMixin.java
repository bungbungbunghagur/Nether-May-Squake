package com.offhandparry.mixin;

import com.nethermaysquake.compat.BelowlandCompat;
import com.offhandparry.parry.ParryManager;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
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

		if (!(self instanceof ServerPlayer player)) {
			return;
		}

		// A successful parry makes the player immune to every kind of damage until its hit-stop ends.
		if (ParryManager.isParryGuarded(player)) {
			cir.setReturnValue(false);
			return;
		}

		// A belowland instant kill that hits again on the next tick stays parried for a moment.
		if (ParryManager.tryBelowlandAfterglow(player, source)) {
			cir.setReturnValue(false);
			return;
		}

		if (!ParryManager.isParrying(player)) {
			return;
		}

		// Falling anvils: the hit is turned aside and the anvil bounces back up.
		if (source.getDirectEntity() instanceof FallingBlockEntity falling
				&& ParryManager.tryDeflectAnvil(player, falling, amount)) {
			cir.setReturnValue(false);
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
			if (ParryManager.tryDeflectExplosion(player, source)) {
				cir.setReturnValue(false);
			}

			return;
		}

		// Melee: the attacking mob is the direct entity. Some modded attacks, such as The Broken
		// Script's null mobs and Sub Anomaly 1, set only the causing entity.
		LivingEntity attacker = source.getDirectEntity() instanceof LivingEntity directAttacker
				? directAttacker
				: (source.getDirectEntity() == null
						&& source.getEntity() instanceof LivingEntity causingAttacker
						? causingAttacker : null);

		if (attacker != null) {
			// On Violent and above, Ethan Prime's phase 2 melee cannot be parried at all.
			if (BelowlandCompat.isEthanPrimeMeleeLocked(attacker)
					|| BelowlandCompat.isPheelyPrimeMeleeLocked(attacker)) {
				return;
			}
			if (ParryManager.tryDeflectMelee(player, attacker, amount)) {
				cir.setReturnValue(false);
				return;
			}
		}

		// Belowland's instant-kill and death-cutscene attacks, including those with no attacker.
		if (ParryManager.tryDeflectBelowland(player, source, amount)) {
			cir.setReturnValue(false);
		}
	}
}
