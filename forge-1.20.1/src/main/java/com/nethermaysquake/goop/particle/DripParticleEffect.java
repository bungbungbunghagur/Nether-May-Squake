package com.nethermaysquake.goop.particle;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;

public record DripParticleEffect(int color, float scale, boolean mature) implements ParticleOptions {
   public static DripParticleEffect fromNetwork(FriendlyByteBuf buf) {
      return new DripParticleEffect(buf.readInt(), buf.readFloat(), buf.readBoolean());
   }

   @Override
   public void writeToNetwork(FriendlyByteBuf buf) {
      buf.writeInt(color);
      buf.writeFloat(scale);
      buf.writeBoolean(mature);
   }

   @Override
   public String writeToString() {
      return this.toString();
   }

   @Override
   public ParticleType<?> getType() {
      return ParticleEffects.DRIP.get();
   }
}
