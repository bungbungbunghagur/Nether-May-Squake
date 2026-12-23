package com.nethermaysquake.goop.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.awt.Color;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;

public class YayCodecs {
   public static final Codec<Integer> HEX = Codec.STRING.xmap(HexFormat::fromHexDigits, Integer::toHexString);
   public static final Codec<Integer> COLOR = Codec.either(
         Codec.either(HEX, Codec.INT).xmap(YayCodecs::unwrap, Either::left),
         Codec.FLOAT.listOf().comapFlatMap(YayCodecs::colorFromFloats, YayCodecs::colorComponentsFromColor)
      )
      .xmap(YayCodecs::unwrap, Either::left);

   public static <T> T unwrap(Either<? extends T, ? extends T> either) {
      return either.map(l -> l, r -> r);
   }

   public static <T> Codec<T> stringResolver(Function<T, String> toString,
         Function<String, T> fromString) {
      return Codec.STRING.comapFlatMap(s -> {
         try {
            T value = fromString.apply(s);
            return value == null
                  ? DataResult.error(() -> "Unknown value: " + s)
                  : DataResult.success(value);
         } catch (RuntimeException e) {
            return DataResult.error(() -> "Invalid value: " + s);
         }
      }, toString);
   }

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
