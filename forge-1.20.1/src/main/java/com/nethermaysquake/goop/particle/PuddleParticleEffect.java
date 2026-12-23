package com.nethermaysquake.goop.particle;

import com.nethermaysquake.goop.data.FinalGoopData;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;

public record PuddleParticleEffect(FinalGoopData data, Direction up) implements ParticleOptions {
   public static PuddleParticleEffect fromNetwork(FriendlyByteBuf buf) {
      FinalGoopData data = FinalGoopData.read(buf);
      Direction up = Direction.from3DDataValue(buf.readVarInt());
      return new PuddleParticleEffect(data, up);
   }

   @Override
   public void writeToNetwork(FriendlyByteBuf buf) {
      data.write(buf);
      buf.writeVarInt(up.get3DDataValue());
   }

   @Override
   public String writeToString() {
      return this.toString();
   }

   @Override
   public ParticleType<?> getType() {
      return ParticleEffects.PUDDLE.get();
   }
}
