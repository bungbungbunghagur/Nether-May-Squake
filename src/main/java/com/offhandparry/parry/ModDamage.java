package com.offhandparry.parry;

import com.offhandparry.OffhandParry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/**
 * The mod's own damage types, defined in {@code data/offhandparry/damage_type}. Every hit an arm
 * lands uses one of these rather than vanilla's player attack, so a mod that resists, absorbs or
 * cancels vanilla damage leaves the arms alone: their damage is its own kind, not a second helping
 * of the player's.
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

	private ModDamage() {
	}

	/** Damage credited to the given player, under one of the mod's own types. */
	public static DamageSource of(LivingEntity attacker, ResourceKey<DamageType> type) {
		return attacker.damageSources().source(type, attacker);
	}

	private static ResourceKey<DamageType> key(String name) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, OffhandParry.id(name));
	}
}
