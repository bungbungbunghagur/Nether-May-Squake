package dev.ultramovement.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.nethermaysquake.NetherMaySquake;
import com.nethermaysquake.compat.MaceCompat;
import com.offhandparry.OffhandParry;
import com.offhandparry.parry.ModDamage;
import com.offhandparry.parry.ParryManager;

import dev.ultramovement.net.MaceHitPayload;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import com.nethermaysquake.network.Network;

/**
 * A mace is swung with the whole body behind it, so every swing lands with the player's speed in it:
 * horizontal and vertical alike, because a slide, a long jump, a fall and a slam all bring their own
 * weight. At a walk a mace already hits for several times a standing swing; sliding into a mob at
 * full speed multiplies it again.
 *
 * <p>Downward speed counts for less than horizontal or upward speed, so a slam no longer turns the
 * mace into a one-hit kill on everything. There is still no ceiling on the other directions: the
 * faster the player is moving the harder it hits.</p>
 *
 * <p>A landed mace hit on a mob is also the ULTRAKILL jackhammer: the client gets a hit-stop, then a
 * wind burst along the camera, and the clink sound plays at the target.</p>
 */
@Mod.EventBusSubscriber(modid = NetherMaySquake.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MaceSpeedDamage {
	/** Extra damage per block a tick of movement: a walk is about 3x a standing hit. */
	private static final double DAMAGE_PER_BLOCK_PER_TICK = 3.0D;
	/**
	 * Downward speed is counted at this fraction, so slams multiply the mace far less than
	 * horizontal or upward speed. Vanilla already adds the fall bonus; this keeps a slam from
	 * four-shotting a Warden while still making it hit harder than a standing swing.
	 */
	private static final double DOWNWARD_SPEED_SCALE = 0.15D;
	/** How long a recent mace hit suppresses the slam impact that would double-hit. */
	private static final int SLAM_SUPPRESS_TICKS = 3;
	/** True player speed, in blocks per tick, that counts as very high speed for the mace. */
	private static final double VERY_HIGH_SPEED = 1.2D;
	/** How long the mace is locked out after a hit landed at very high speed (7 seconds). */
	private static final int HIGH_SPEED_COOLDOWN_TICKS = 140;
	/** Last game time each player landed a mace hit on a mob. */
	private static final Map<UUID, Long> LAST_MACE_HIT = new HashMap<>();
	/** Last game time each player started a very high speed mace hit. */
	private static final Map<UUID, Long> HIGH_SPEED_HIT = new HashMap<>();

	private MaceSpeedDamage() {
	}

	/** Blocks mace attacks while its cooldown is running. */
	@SubscribeEvent
	public static void onAttack(AttackEntityEvent event) {
		Player player = event.getEntity();
		if (MaceCompat.isMace(player.getMainHandItem()) && player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem())) {
			event.setCanceled(true);
		}
	}

	/**
	 * The player behind a mace swing. The swing's source is converted to the mod's own MACE type
	 * before it lands, so both the custom type and a plain player attack count.
	 */
	private static ServerPlayer macePlayer(DamageSource source) {
		if (source == null) {
			return null;
		}
		if (!source.is(ModDamage.MACE) && !(source.getEntity() instanceof Player)) {
			return null;
		}
		Entity direct = source.getDirectEntity();
		Entity cause = source.getEntity();
		Entity attacker = direct instanceof Player ? direct : (cause instanceof Player ? cause : null);
		if (attacker instanceof ServerPlayer player && MaceCompat.isMace(player.getMainHandItem())) {
			return player;
		}
		return null;
	}

	@SubscribeEvent
	public static void onIncomingDamage(LivingHurtEvent event) {
		// Only the player's own mace swing: their shots and other damage are left alone.
		ServerPlayer player = macePlayer(event.getSource());
		if (player == null) {
			return;
		}

		// Horizontal and upward speed count in full; downward slam speed counts for less.
		Vec3 velocity = player.getDeltaMovement();
		double upOrHorizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z
				+ Math.max(0.0D, velocity.y) * Math.max(0.0D, velocity.y));
		double downward = Math.max(0.0D, -velocity.y) * DOWNWARD_SPEED_SCALE;
		double speed = upOrHorizontal + downward;

		if (speed > 1.0E-4D) {
			event.setAmount((float) (event.getAmount()
					* (1.0D + speed * DAMAGE_PER_BLOCK_PER_TICK)));
		}

		// Remember a very fast swing so the cooldown starts once the hit actually lands.
		if (velocity.length() >= VERY_HIGH_SPEED) {
			HIGH_SPEED_HIT.put(player.getUUID(), player.level().getGameTime());
		}
	}

	/**
	 * A mace hit that actually landed on a mob: play the clink at the target, freeze the client for
	 * the hit-stop, and let it fire the wind burst after the freeze. The client also clears any slam
	 * state so the same swing cannot land a slam impact as well.
	 */
	@SubscribeEvent
	public static void onDamagePost(LivingDamageEvent event) {
		if (event.getAmount() <= 0.0F) {
			return;
		}
		LivingEntity target = event.getEntity();
		if (target instanceof Player) {
			return;
		}
		ServerPlayer player = macePlayer(event.getSource());
		if (player == null) {
			return;
		}

		// A mace hit on a mob that is flashing the yellow parry warning takes its attack away
		// and counts as a parry.
		ParryManager.tryMaceParry(player, target);

		long now = player.level().getGameTime();
		Long highSpeedAt = HIGH_SPEED_HIT.remove(player.getUUID());
		if (highSpeedAt != null && highSpeedAt == now) {
			player.getCooldowns().addCooldown(player.getMainHandItem().getItem(), HIGH_SPEED_COOLDOWN_TICKS);
		}
		Long last = LAST_MACE_HIT.get(player.getUUID());
		if (last != null && last == now) {
			// One swing that touched several mobs still makes one wind burst.
			return;
		}
		LAST_MACE_HIT.put(player.getUUID(), now);

		if (!(target.level() instanceof ServerLevel level)) {
			return;
		}

		level.playSound(null, target.getX(), target.getEyeY(), target.getZ(),
				OffhandParry.WHIPLASH_CLINK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
		Network.sendToPlayer(player,
				new MaceHitPayload(target.getX(), target.getEyeY(), target.getZ()));
		ParryManager.freezeForMaceHit(player);
	}

	public static boolean wasMaceHitRecently(ServerPlayer player, int ticks) {
		Long last = LAST_MACE_HIT.get(player.getUUID());
		return last != null && player.level().getGameTime() - last <= ticks;
	}

	public static void clear() {
		LAST_MACE_HIT.clear();
		HIGH_SPEED_HIT.clear();
	}
}
