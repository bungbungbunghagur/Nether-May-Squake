package com.nethermaysquake.goop.particle;

import com.nethermaysquake.goop.data.FinalGoopData;
import java.util.Optional;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record SplatterParticleEffect(FinalGoopData data, Optional<ResourceLocation> effectOverride) implements ParticleOptions {
   public static SplatterParticleEffect fromNetwork(FriendlyByteBuf buf) {
      FinalGoopData data = FinalGoopData.read(buf);
      ResourceLocation override = buf.readBoolean() ? buf.readResourceLocation() : null;
      return new SplatterParticleEffect(data, Optional.ofNullable(override));
   }

   @Override
   public void writeToNetwork(FriendlyByteBuf buf) {
      data.write(buf);
      buf.writeBoolean(effectOverride.isPresent());
      effectOverride.ifPresent(buf::writeResourceLocation);
   }

   @Override
   public String writeToString() {
      return this.toString();
   }

   @Override
   public ParticleType<?> getType() {
      return ParticleEffects.SPLATTER.get();
   }
}
