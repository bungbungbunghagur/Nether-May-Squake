package com.nethermaysquake.goop.particle;

import com.nethermaysquake.goop.data.FinalGoopData;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.codec.StreamCodec;

public record PuddleParticleEffect(FinalGoopData data, Direction up) implements ParticleOptions {
   public static final MapCodec<PuddleParticleEffect> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(FinalGoopData.CODEC.forGetter(PuddleParticleEffect::data), Direction.CODEC.fieldOf("up").forGetter(PuddleParticleEffect::up))
            .apply(instance, PuddleParticleEffect::new)
   );
   public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, PuddleParticleEffect> PACKET_CODEC = StreamCodec.composite(
      FinalGoopData.PACKET_CODEC, PuddleParticleEffect::data, Direction.STREAM_CODEC, PuddleParticleEffect::up, PuddleParticleEffect::new
   );

   public net.minecraft.core.particles.ParticleType<?> getType() {
      return ParticleEffects.PUDDLE.get();
   }
}
