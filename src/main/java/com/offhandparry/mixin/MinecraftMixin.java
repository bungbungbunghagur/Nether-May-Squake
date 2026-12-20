package com.offhandparry.mixin;

import com.offhandparry.client.OffhandParryClient;
import com.nethermaysquake.compat.BelowlandCompat;
import dev.ultramovement.client.MaceClient;
import dev.ultramovement.combat.MaceHitbox;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Freeze frame on a successful parry: the client stops ticking (movement, entities, animations)
 * while rendering keeps going, so the hit reads as a short hit-stop.
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Shadow
	@Final
	private MouseHandler mouseHandler;

	@Shadow
	protected int missTime;

	/**
	 * Mace swings are forgiving at close range: when the crosshair hits no entity, use the
	 * 2-block box held in front of the player and turned with their view, clipped in front of
	 * the camera, before falling back to blocks. Normal ray hits on entities are left to vanilla.
	 */
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void nethermaysquake$maceCubeAttack(CallbackInfoReturnable<Boolean> cir) {
		Minecraft self = (Minecraft) (Object) this;

		if (missTime > 0 || self.player == null || self.gameMode == null || self.level == null
				|| self.hitResult == null || self.player.isSpectator() || self.player.isHandsBusy()) {
			return;
		}

		ItemStack stack = self.player.getMainHandItem();

		if (!stack.is(Items.MACE) || !stack.isItemEnabled(self.level.enabledFeatures())) {
			return;
		}

		// A direct entity hit already has a target; only misses and block hits use the cube.
		if (self.hitResult.getType() == HitResult.Type.ENTITY) {
			return;
		}

		Entity target = MaceHitbox.findTarget(self.player);

		if (target == null) {
			return;
		}

		self.gameMode.attack(self.player, target);
		self.player.swing(InteractionHand.MAIN_HAND);
		cir.setReturnValue(true);
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void offhandparry$freezeFrame(CallbackInfo ci) {
		if (MaceClient.isFreezeFrameActive()) {
			// The world is frozen, but the camera still turns: the turn made during this hit-stop
			// is what aims the wind burst that follows it.
			Minecraft self = (Minecraft) (Object) this;
			keepAudioTicking();
			if (self.player != null && self.screen == null) {
				((MouseHandlerAccessor) mouseHandler).offhandparry$turnPlayer(1.0D);
			}
			ci.cancel();
			return;
		}

		if (OffhandParryClient.isFreezeFrameActive()) {
			keepAudioTicking();
			ci.cancel();
		}
	}

	/**
	 * The freeze frame cancels {@code Minecraft.tick()}, which normally ticks the sound engine and
	 * fires {@code ClientTickEvent.Post}. Skipping the sound engine starves streaming music until
	 * the channel is dropped, and Belowland's parry effect pauses sound on that post event and
	 * only resumes it when the event ticks again. Keep both running during the freeze.
	 */
	private void keepAudioTicking() {
		Minecraft self = (Minecraft) (Object) this;
		self.getSoundManager().tick(false);
		BelowlandCompat.tickClientAudioTick();
	}
}
