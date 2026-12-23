package com.nethermaysquake.goop.client.emitter;

import com.nethermaysquake.goop.data.YayCodecs;

import com.mojang.serialization.Codec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

public interface EntityTypeReference {
   Codec<EntityTypeReference> CODEC = YayCodecs.stringResolver(Object::toString, EntityTypeReference::create);

   boolean isOf(net.minecraft.world.entity.EntityType<?> var1);

   default boolean isOf(ResourceLocation id) {
      net.minecraft.world.entity.EntityType<?> type = (EntityType)BuiltInRegistries.ENTITY_TYPE.get(id);
      return type != null && this.isOf(type);
   }

   static EntityTypeReference create(String value) {
      if (value.startsWith("#")) {
         ResourceLocation tag = ResourceLocation.tryParse(value.substring(1));
         return tag == null ? null : new EntityTypeReference.Tag(TagKey.create(Registries.ENTITY_TYPE, tag));
      } else {
         ResourceLocation id = ResourceLocation.tryParse(value);
         if (id == null) {
            return null;
         } else {
            net.minecraft.world.entity.EntityType<?> type = (EntityType)BuiltInRegistries.ENTITY_TYPE.get(id);
            return type == null ? null : new EntityTypeReference.Single(type);
         }
      }
   }

   public static record Single(net.minecraft.world.entity.EntityType<?> type) implements EntityTypeReference {
      @Override
      public boolean isOf(net.minecraft.world.entity.EntityType<?> type) {
         return this.type.equals(type);
      }

      @Override
      public String toString() {
         return BuiltInRegistries.ENTITY_TYPE.getKey(this.type).toString();
      }
   }

   public static record Tag(net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> tag) implements EntityTypeReference {
      @Override
      public boolean isOf(net.minecraft.world.entity.EntityType<?> type) {
         return type.is(this.tag);
      }

      @Override
      public String toString() {
         return "#" + this.tag.location();
      }
   }
}
