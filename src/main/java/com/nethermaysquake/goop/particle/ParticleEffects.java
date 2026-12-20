package com.nethermaysquake.goop.particle;

import com.nethermaysquake.goop.Goop;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ParticleEffects {
   public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
           DeferredRegister.create(Registries.PARTICLE_TYPE, Goop.MOD_ID);

   public static final DeferredHolder<ParticleType<?>, ParticleType<SplatterParticleEffect>> SPLATTER =
           PARTICLE_TYPES.register("splatter", () -> new ParticleType<SplatterParticleEffect>(true) {
              @Override
              public MapCodec<SplatterParticleEffect> codec() {
                 return SplatterParticleEffect.CODEC;
              }

              @Override
              public StreamCodec<? super RegistryFriendlyByteBuf, SplatterParticleEffect> streamCodec() {
                 return SplatterParticleEffect.PACKET_CODEC;
              }
           });

   public static final DeferredHolder<ParticleType<?>, ParticleType<PuddleParticleEffect>> PUDDLE =
           PARTICLE_TYPES.register("puddle", () -> new ParticleType<PuddleParticleEffect>(true) {
              @Override
              public MapCodec<PuddleParticleEffect> codec() {
                 return PuddleParticleEffect.CODEC;
              }

              @Override
              public StreamCodec<? super RegistryFriendlyByteBuf, PuddleParticleEffect> streamCodec() {
                 return PuddleParticleEffect.PACKET_CODEC;
              }
           });

   public static final DeferredHolder<ParticleType<?>, ParticleType<DripParticleEffect>> DRIP =
           PARTICLE_TYPES.register("drip", () -> new ParticleType<DripParticleEffect>(true) {
              @Override
              public MapCodec<DripParticleEffect> codec() {
                 return DripParticleEffect.CODEC;
              }

              @Override
              public StreamCodec<? super RegistryFriendlyByteBuf, DripParticleEffect> streamCodec() {
                 return DripParticleEffect.PACKET_CODEC;
              }
           });

   private ParticleEffects() {
   }
}
