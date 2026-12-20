package com.nethermaysquake.goop.particle;

import com.nethermaysquake.goop.data.FinalGoopData;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record SplatterParticleEffect(FinalGoopData data, Optional<net.minecraft.resources.ResourceLocation> effectOverride) implements ParticleOptions {
   public static final MapCodec<SplatterParticleEffect> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
               FinalGoopData.CODEC.forGetter(SplatterParticleEffect::data),
               ResourceLocation.CODEC.optionalFieldOf("effect-override").forGetter(SplatterParticleEffect::effectOverride)
            )
            .apply(instance, SplatterParticleEffect::new)
   );
   public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SplatterParticleEffect> PACKET_CODEC = StreamCodec.composite(
      FinalGoopData.PACKET_CODEC,
      SplatterParticleEffect::data,
      ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC),
      SplatterParticleEffect::effectOverride,
      SplatterParticleEffect::new
   );

   public net.minecraft.core.particles.ParticleType<?> getType() {
      return ParticleEffects.SPLATTER.get();
   }
}
