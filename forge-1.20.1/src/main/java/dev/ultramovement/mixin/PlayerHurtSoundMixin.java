package dev.ultramovement.mixin;

import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.ModSounds;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The player's own hurt noise instead of vanilla's. Player declares the override, so this has to
 * be mixed into Player rather than LivingEntity.
 */
@Mixin(Player.class)
public abstract class PlayerHurtSoundMixin {
	@Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
	private void ultramovement$hurtSound(DamageSource source,
			CallbackInfoReturnable<SoundEvent> cir) {
		if (MovementConfig.get().soundsEnabled) {
			cir.setReturnValue(ModSounds.HURT.get());
		}
	}
}
