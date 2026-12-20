package com.nethermaysquake.goop.data;

import com.nethermaysquake.goop.particle.WaterHandling;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;

public record FinalGoopData(int color, float scale, boolean mature, WaterHandling waterHandling, boolean drip, boolean deform) {
   public static final MapCodec<FinalGoopData> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
               Codec.INT.fieldOf("color").forGetter(FinalGoopData::color),
               ExtraCodecs.POSITIVE_FLOAT.fieldOf("scale").forGetter(FinalGoopData::scale),
               Codec.BOOL.optionalFieldOf("mature", false).forGetter(FinalGoopData::mature),
               WaterHandling.CODEC.optionalFieldOf("waterhandling", WaterHandling.REPLACE_WITH_CLOUD_PARTICLE).forGetter(FinalGoopData::waterHandling),
               Codec.BOOL.optionalFieldOf("drip", true).forGetter(FinalGoopData::drip),
               Codec.BOOL.optionalFieldOf("deform", true).forGetter(FinalGoopData::deform)
            )
            .apply(instance, FinalGoopData::new)
   );
   public static final net.minecraft.network.codec.StreamCodec<ByteBuf, FinalGoopData> PACKET_CODEC = ByteBufCodecs.fromCodec(CODEC.codec());
}
