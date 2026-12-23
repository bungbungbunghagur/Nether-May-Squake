package com.nethermaysquake.goop.particle;

import com.nethermaysquake.goop.data.YayCodecs;

import com.mojang.serialization.Codec;

public enum WaterHandling {
   REMOVE_PARTICLE,
   REPLACE_WITH_CLOUD_PARTICLE,
   IGNORE;

   public static final Codec<WaterHandling> CODEC = YayCodecs.stringResolver(Enum::name, WaterHandling::valueOf);
}
