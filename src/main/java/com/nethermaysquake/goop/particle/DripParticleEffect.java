package com.nethermaysquake.goop.particle;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.PrimitiveCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

public record DripParticleEffect(int color, float scale, boolean mature) implements ParticleOptions {
   public static final MapCodec<DripParticleEffect> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
               ExtraCodecs.ARGB_COLOR_CODEC.fieldOf("color").forGetter(DripParticleEffect::color),
               ExtraCodecs.POSITIVE_FLOAT.fieldOf("scale").forGetter(DripParticleEffect::scale),
               PrimitiveCodec.BOOL.fieldOf("mature").forGetter(DripParticleEffect::mature)
            )
            .apply(instance, DripParticleEffect::new)
   );
   public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, DripParticleEffect> PACKET_CODEC = StreamCodec.composite(
      ByteBufCodecs.INT,
      DripParticleEffect::color,
      ByteBufCodecs.FLOAT,
      DripParticleEffect::scale,
      ByteBufCodecs.fromCodec(PrimitiveCodec.BOOL),
      DripParticleEffect::mature,
      DripParticleEffect::new
   );

   public net.minecraft.core.particles.ParticleType<?> getType() {
      return ParticleEffects.DRIP.get();
   }
}
