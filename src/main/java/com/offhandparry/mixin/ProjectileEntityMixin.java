package com.offhandparry.mixin;

import com.offhandparry.parry.ParryManager;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// AbstractWindCharge overrides canHitEntity without calling super, so it is targeted directly.
@Mixin({Projectile.class, AbstractWindCharge.class})
public abstract class ProjectileEntityMixin {
	@Inject(method = "canHitEntity(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void offhandparry$parryProjectile(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		Projectile projectile = (Projectile) (Object) this;

		// Already parried: keep it from hitting anything else before it is removed.
		if (ParryManager.isDeflected(projectile)) {
			cir.setReturnValue(false);
			return;
		}

		if (!(entity instanceof ServerPlayer player)) {
			return;
		}

		if (ParryManager.tryDeflect(player, projectile)) {
			cir.setReturnValue(false);
		}
	}
}
