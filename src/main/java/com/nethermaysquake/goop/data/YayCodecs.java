package com.nethermaysquake.goop.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.awt.Color;
import java.util.HexFormat;
import java.util.List;

public class YayCodecs {
   public static final Codec<Integer> HEX = Codec.STRING.xmap(HexFormat::fromHexDigits, Integer::toHexString);
   public static final Codec<Integer> COLOR = Codec.either(
         Codec.either(HEX, Codec.INT).xmap(Either::unwrap, Either::left),
         Codec.FLOAT.listOf(3, 4).comapFlatMap(YayCodecs::colorFromFloats, YayCodecs::colorComponentsFromColor)
      )
      .xmap(Either::unwrap, Either::left);

   public static DataResult<Integer> colorFromFloats(List<Float> floats) {
      return floats.size() >= 3
         ? DataResult.success(new Color(floats.get(0), floats.get(1), floats.get(2), floats.size() >= 4 ? floats.get(3) : 1.0F).getRGB())
         : DataResult.error(() -> "Input is not a List of 3 or 4 Elements.");
   }

   public static List<Float> colorComponentsFromColor(int color) {
      float[] components = new Color(color).getColorComponents(null);
      return components.length >= 3
         ? List.of(components[0], components[1], components[2], components.length >= 4 ? components[3] : 1.0F)
         : List.of(1.0F, 0.0F, 1.0F, 1.0F);
   }
}
