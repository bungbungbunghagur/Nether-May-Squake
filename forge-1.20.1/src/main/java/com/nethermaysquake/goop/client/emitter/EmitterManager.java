package com.nethermaysquake.goop.client.emitter;

import com.nethermaysquake.config.MovementConfig;
import com.nethermaysquake.goop.Goop;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Multimap;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.Reader;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Loads and runs the data-driven Goop emitters ({@code goop_emitters/*.json}). */
public class EmitterManager extends SimplePreparableReloadListener<Map<ResourceLocation, AbstractEmitter>> {
   private final DynamicOps<JsonElement> ops = JsonOps.INSTANCE;
   private final FileToIdConverter finder = FileToIdConverter.json("goop_emitters");
   static Map<ResourceLocation, AbstractEmitter> emittersById = Map.of();
   static Multimap<EmitterType, AbstractEmitter> emittersByType = ArrayListMultimap.create();

   @Override
   protected Map<ResourceLocation, AbstractEmitter> prepare(ResourceManager manager, ProfilerFiller profiler) {
      ImmutableMap.Builder<ResourceLocation, AbstractEmitter> map = ImmutableMap.builder();
      for (Entry<ResourceLocation, Resource> entry : this.finder.listMatchingResources(manager).entrySet()) {
         ResourceLocation key = entry.getKey();
         ResourceLocation resourceId = this.finder.fileToId(key);
         try (Reader reader = entry.getValue().openAsReader()) {
            com.mojang.serialization.DataResult<AbstractEmitter> parsed =
                    EmitterType.CODEC.parse(this.ops, JsonParser.parseReader(reader));
            parsed.result().ifPresentOrElse(value -> map.put(resourceId, value),
                    () -> parsed.error().ifPresent(error -> Goop.LOGGER.error(
                            "Couldn't parse data file '{}' from '{}': {}",
                            resourceId, key, error.message())));
         } catch (IOException | JsonParseException | IllegalArgumentException e) {
            Goop.LOGGER.error("Couldn't parse data file '{}' from '{}'", resourceId, key, e);
         }
      }
      return map.build();
   }

   @Override
   protected void apply(Map<ResourceLocation, AbstractEmitter> prepared, ResourceManager manager,
           ProfilerFiller profiler) {
      emittersById = prepared;
      emittersByType = ArrayListMultimap.create();
      for (AbstractEmitter emitter : prepared.values()) {
         emittersByType.put(emitter.getType(), emitter);
      }
   }

   	/** Blood particle count multiplier: 0 at intensity 0, 1 at 50, 2 at 100. */
	public static float bloodMultiplier() {
		return MovementConfig.get().bloodIntensity / 50.0F;
	}

	public static boolean bloodOff() {
		return MovementConfig.get().bloodIntensity <= 0;
	}

	   	public static void onDamage(LivingEntity entity, Holder<DamageType> damageType, float amount) {
		// Players never bleed: the blood effects belong to mobs only.
		if (entity instanceof Player || damageType == null || bloodOff()) {
			return;
		}
      for (AbstractEmitter i : emittersByType.get(EmitterType.DAMAGE)) {
         if (!matchesAnyEntityType(i.targets, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
            continue;
         }
         if (!(i instanceof DamageEmitter emitter)) {
            continue;
         }
         Optional<ResourceKey<DamageType>> damageTypeKey = damageType.unwrapKey();
         if ((damageTypeKey.isPresent() && damageTypeKey.get().equals(DamageTypes.GENERIC_KILL))
                 || !matchesAnyDamageType(emitter.damageTypes, damageType)) {
            continue;
         }
         emitter.emit(entity, amount);
      }
   }

   	public static void onDeath(LivingEntity entity, Holder<DamageType> damageType) {
		if (entity instanceof Player || damageType == null || bloodOff()) {
			return;
		}
      for (AbstractEmitter i : emittersByType.get(EmitterType.DEATH)) {
         if (!matchesAnyEntityType(i.targets, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
            continue;
         }
         if (!(i instanceof DeathEmitter emitter)) {
            continue;
         }
         if (!matchesAnyDamageType(emitter.damageTypes, damageType)) {
            continue;
         }
         emitter.emit(entity);
      }
   }

   	public static void onLand(LivingEntity entity, float fallHeight) {
		if (entity instanceof Player || bloodOff()) {
			return;
		}
		for (AbstractEmitter i : emittersByType.get(EmitterType.LANDING)) {
         if (!matchesAnyEntityType(i.targets, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
            continue;
         }
         if (i instanceof LandingEmitter emitter) {
            emitter.emit(entity, fallHeight);
         }
      }
   }

   private static boolean matchesAnyEntityType(List<EntityTypeReference> list, ResourceLocation id) {
      if (list.isEmpty()) {
         return true;
      }
      if (id == null) {
         return false;
      }
      for (EntityTypeReference ref : list) {
         if (ref.isOf(id)) {
            return true;
         }
      }
      return false;
   }

   private static boolean matchesAnyDamageType(List<DamageTypeReference> list, Holder<DamageType> entry) {
      for (DamageTypeReference ref : list) {
         if (ref.isOf(entry)) {
            return true;
         }
      }
      return list.isEmpty();
   }
}
