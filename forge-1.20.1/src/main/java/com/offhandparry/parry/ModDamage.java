package com.offhandparry.parry;

import com.nethermaysquake.compat.DamageCompat;

import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.compat.MaceCompat;
import com.nethermaysquake.compat.SisyphusPrime;
import com.offhandparry.OffhandParry;
import com.offhandparry.mixin.LivingEntityHurtInvoker;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;

/**
 * The mod's own damage types, defined in {@code data/offhandparry/damage_type}. Every hit an
 * ULTRAKILL feature lands uses one of these rather than vanilla's player attack or falling block
 * damage, so a mob that resists, absorbs or cancels vanilla damage leaves them alone: their damage
 * is its own kind, not a second helping of the player's.
 */
public final class ModDamage {
	/** The fist: feedbacker and knuckleblaster punches. */
	public static final ResourceKey<DamageType> PUNCH = key("arm_punch");
	/** The knuckleblaster's shockwave. */
	public static final ResourceKey<DamageType> SHOCKWAVE = key("arm_shockwave");
	/** The whiplash's spear biting into a catch. */
	public static final ResourceKey<DamageType> WHIPLASH = key("whiplash");
	/** A parried hit going straight back to whoever threw it. */
	public static final ResourceKey<DamageType> RIPOSTE = key("riposte");
	/** A falling, thrown or parried anvil landing on a mob. */
	public static final ResourceKey<DamageType> ANVIL = key("anvil");
	/** The mace's ULTRAKILL jackhammer hit. */
	public static final ResourceKey<DamageType> MACE = key("mace");
	/** The blast of a parried TNT or a parry-boosted projectile. */
	public static final ResourceKey<DamageType> PARRY_BLAST = key("parry_blast");
	/** A reflected or parry-boosted projectile hitting a mob. */
	public static final ResourceKey<DamageType> PARRY_SHOT = key("parry_shot");

	private ModDamage() {
	}

	/** True for any damage dealt by an ULTRAKILL feature of this mod. */
	public static boolean isUltraDamage(DamageSource source) {
		return source != null && (isArmDamage(source) || source.is(ANVIL) || source.is(MACE)
				|| source.is(PARRY_BLAST) || source.is(PARRY_SHOT)
				|| source.is(dev.ultramovement.UltraDamageTypes.SLAM));
	}

	/** True for damage dealt by the Feedbacker or Knuckleblaster, including parry ripostes. */
	public static boolean isArmDamage(DamageSource source) {
		return source != null && (source.is(PUNCH) || source.is(SHOCKWAVE) || source.is(RIPOSTE)
				|| source.is(WHIPLASH) || source.is(ANVIL) || source.is(MACE)
				|| source.is(PARRY_BLAST) || source.is(PARRY_SHOT)
				|| source.is(dev.ultramovement.UltraDamageTypes.SLAM));
	}

	/** Damage credited to the given player, under one of the mod's own types. */
	public static DamageSource of(LivingEntity attacker, ResourceKey<DamageType> type) {
		return DamageCompat.source(attacker, type, attacker);
	}

	/**
	 * Converts damage that is about to land into the mod's own custom type when it came from an
	 * ULTRAKILL feature: a player's mace swing, an anvil, a parried TNT blast, a boosted or
	 * reflected shot. Called from the {@code LivingEntity.hurt} mixin before anything reads the
	 * source, so the whole hit (damage, death message, knockback) uses the custom type.
	 */
	public static DamageSource convertSource(LivingEntity target, DamageSource source) {
		if (source == null || isUltraDamage(source)) {
			return source;
		}
		Entity direct = source.getDirectEntity();
		Entity cause = source.getEntity();
		boolean resist = isHorrorMob(target) && !isProtectedBoss(target);

		// The player's mace swing: the ULTRAKILL jackhammer.
		if (source.getEntity() instanceof Player && direct instanceof Player player
				&& cause instanceof Player && MaceCompat.isMace(player.getMainHandItem())) {
			return resist ? DamageCompat.source(target, MACE)
					: DamageCompat.source(target, MACE, player);
		}

		// Any anvil hurt: thrown, parried, or simply falling on a mob.
		if (direct instanceof FallingBlockEntity anvil && AnvilParry.isAnvil(anvil)
				&& (source.is(DamageTypes.FALLING_ANVIL) || source.is(DamageTypes.FALLING_BLOCK))) {
			Entity owner = AnvilParry.ownerOf(anvil);
			return DamageCompat.source(target, ANVIL, anvil, resist ? null : owner);
		}

		// A parried TNT or a parry-boosted projectile bursting on impact.
		if (source.is(DamageTypeTags.IS_EXPLOSION) && direct instanceof Projectile projectile
				&& ParryManager.isBoostedProjectile(projectile)) {
			return DamageCompat.source(target, PARRY_BLAST, projectile, resist ? null : cause);
		}
		if (source.is(DamageTypeTags.IS_EXPLOSION) && direct != null
				&& ParryManager.isParriedTnt(direct)) {
			return DamageCompat.source(target, PARRY_BLAST, direct, resist ? null : cause);
		}

		// A reflected or boosted shot landing its own hit.
		if (direct instanceof Projectile projectile
				&& (ParryManager.isReflectedShot(projectile)
						|| ParryManager.isBoostedProjectile(projectile))) {
			return DamageCompat.source(target, PARRY_SHOT, projectile, resist ? null : cause);
		}

		return source;
	}

	/**
	 * Deals one of the mod's custom damage types, with fallbacks so horror mobs cannot shrug it
	 * off. If the normal hit is refused, it is tried again with nobody behind it, and as a last
	 * resort the damage is applied straight to a horror mob that refuses every normal hit.
	 */
	public static boolean dealUltraDamage(LivingEntity target, DamageSource source, float amount) {
		if (target == null || source == null || amount <= 0.0F) {
			return false;
		}
		boolean landed = target.hurt(source, amount);
		if (landed || target.isDeadOrDying()) {
			return landed;
		}
		ResourceKey<DamageType> key = source.typeHolder().unwrapKey().orElse(null);
		if (key != null) {
			DamageSource loose = DamageCompat.source(target, key);
			landed = target.hurt(loose, amount);
			if (landed || target.isDeadOrDying()) {
				return landed;
			}
		}
		if (isHorrorMob(target) && !isProtectedBoss(target) && target.invulnerableTime <= 10) {
			forceHurt(target, source, amount);
			return true;
		}
		return false;
	}

	/** Applies the damage directly to a mob whose hurt logic refuses everything. */
	private static void forceHurt(LivingEntity target, DamageSource source, float amount) {
		float health = target.getHealth();
		float absorption = target.getAbsorptionAmount();
		((LivingEntityHurtInvoker) target).offhandparry$actuallyHurt(source, amount);
		boolean reduced = target.isDeadOrDying() || target.getHealth() < health
				|| target.getAbsorptionAmount() < absorption;
		if (!reduced && target.isAlive()) {
			float left = Math.max(0.0F, health - amount);
			target.setHealth(left);
			if (left <= 0.0F) {
				target.die(source);
			}
		} else if (target.isDeadOrDying()) {
			target.die(source);
		}
	}

	/** True for the horror mobs the mod's custom damage must always reach. */
	public static boolean isHorrorMob(Entity entity) {
		if (entity == null) {
			return false;
		}
		if (BelowlandCompat.isBelowlandEntity(entity)) {
			return true;
		}
		ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
		return id != null && ("thebrokenscript".equals(id.getNamespace())
				|| "belowland".equals(id.getNamespace()));
	}

	/** Prime bosses keep their own scripted phases, so the last-resort fallback leaves them alone. */
	private static boolean isProtectedBoss(LivingEntity entity) {
		if (entity.getClass().getName().startsWith("com.lock.belowland.entity.EthanEntity")) {
			return true;
		}
		return SisyphusPrime.isPheely(entity) || SisyphusPrime.isBoss(entity);
	}

	private static ResourceKey<DamageType> key(String name) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, OffhandParry.id(name));
	}
}
