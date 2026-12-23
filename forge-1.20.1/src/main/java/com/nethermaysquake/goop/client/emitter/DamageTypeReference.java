package com.nethermaysquake.goop.client.emitter;

import com.nethermaysquake.goop.data.YayCodecs;

import com.mojang.serialization.Codec;
import java.util.Objects;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

public interface DamageTypeReference {
   Codec<DamageTypeReference> CODEC = YayCodecs.stringResolver(Objects::toString, DamageTypeReference::create);

   boolean isOf(net.minecraft.core.Holder<net.minecraft.world.damagesource.DamageType> var1);

   static DamageTypeReference create(String value) {
      if (value.startsWith("#")) {
         ResourceLocation tag = ResourceLocation.tryParse(value.substring(1));
         return tag == null ? null : new DamageTypeReference.Tag(TagKey.create(Registries.DAMAGE_TYPE, tag));
      } else {
         ResourceLocation id = ResourceLocation.tryParse(value);
         return id == null ? null : new DamageTypeReference.Single(id);
      }
   }

   public static record Single(ResourceLocation v) implements DamageTypeReference {
      @Override
      public boolean isOf(net.minecraft.core.Holder<net.minecraft.world.damagesource.DamageType> type) {
         return type.unwrapKey().map(key -> key.location().equals(this.v)).orElse(false);
      }
   }

   public static record Tag(net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> tag) implements DamageTypeReference {
      @Override
      public boolean isOf(net.minecraft.core.Holder<net.minecraft.world.damagesource.DamageType> type) {
         return type.is(this.tag);
      }
   }
}
