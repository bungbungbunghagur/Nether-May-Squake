package com.nethermaysquake.goop.data;

import com.nethermaysquake.goop.particle.WaterHandling;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;

public record FinalGoopData(int color, float scale, boolean mature, WaterHandling waterHandling, boolean drip, boolean deform) {
   public static final MapCodec<FinalGoopData> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
               Codec.INT.fieldOf("color").forGetter(FinalGoopData::color),
               Codec.FLOAT.fieldOf("scale").forGetter(FinalGoopData::scale),
               Codec.BOOL.optionalFieldOf("mature", false).forGetter(FinalGoopData::mature),
               WaterHandling.CODEC.optionalFieldOf("waterhandling", WaterHandling.REPLACE_WITH_CLOUD_PARTICLE).forGetter(FinalGoopData::waterHandling),
               Codec.BOOL.optionalFieldOf("drip", true).forGetter(FinalGoopData::drip),
               Codec.BOOL.optionalFieldOf("deform", true).forGetter(FinalGoopData::deform)
            )
            .apply(instance, FinalGoopData::new)
   );

   public void write(FriendlyByteBuf buf) {
      buf.writeInt(color);
      buf.writeFloat(scale);
      buf.writeBoolean(mature);
      buf.writeVarInt(waterHandling.ordinal());
      buf.writeBoolean(drip);
      buf.writeBoolean(deform);
   }

   public static FinalGoopData read(FriendlyByteBuf buf) {
      int color = buf.readInt();
      float scale = buf.readFloat();
      boolean mature = buf.readBoolean();
      WaterHandling handling = WaterHandling.values()[Math.min(WaterHandling.values().length - 1, buf.readVarInt())];
      boolean drip = buf.readBoolean();
      boolean deform = buf.readBoolean();
      return new FinalGoopData(color, scale, mature, handling, drip, deform);
   }
}
