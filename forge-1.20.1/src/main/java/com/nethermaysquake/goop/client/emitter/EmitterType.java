package com.nethermaysquake.goop.client.emitter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.StringRepresentable;

public enum EmitterType implements net.minecraft.util.StringRepresentable {
   DAMAGE(DamageEmitter.CODEC),
   DEATH(DeathEmitter.CODEC),
   LANDING(LandingEmitter.CODEC);

   public static final Codec<AbstractEmitter> CODEC = StringRepresentable.fromEnum(EmitterType::values)
      .dispatch("type", AbstractEmitter::getType, type -> type.getCodec().codec());
   public final MapCodec<? extends AbstractEmitter> codec;

   private EmitterType(MapCodec<? extends AbstractEmitter> codec) {
      this.codec = codec;
   }

   public String getSerializedName() {
      return this.name();
   }

   public MapCodec<? extends AbstractEmitter> getCodec() {
      return this.codec;
   }
}
