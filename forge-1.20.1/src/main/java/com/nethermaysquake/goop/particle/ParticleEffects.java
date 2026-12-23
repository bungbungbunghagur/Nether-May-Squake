package com.nethermaysquake.goop.particle;

import com.nethermaysquake.goop.Goop;
import net.minecraft.core.particles.ParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ParticleEffects {
   public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
           DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Goop.MOD_ID);

   public static final RegistryObject<ParticleType<SplatterParticleEffect>> SPLATTER =
           PARTICLE_TYPES.register("splatter", () -> new com.nethermaysquake.compat.CompatParticleType<>(true, SplatterParticleEffect::fromNetwork));

   public static final RegistryObject<ParticleType<PuddleParticleEffect>> PUDDLE =
           PARTICLE_TYPES.register("puddle", () -> new com.nethermaysquake.compat.CompatParticleType<>(true, PuddleParticleEffect::fromNetwork));

   public static final RegistryObject<ParticleType<DripParticleEffect>> DRIP =
           PARTICLE_TYPES.register("drip", () -> new com.nethermaysquake.compat.CompatParticleType<>(true, DripParticleEffect::fromNetwork));

   private ParticleEffects() {
   }
}
