package com.nethermaysquake.goop.client;

import com.nethermaysquake.goop.Goop;
import com.nethermaysquake.goop.client.emitter.EmitterManager;
import com.nethermaysquake.goop.client.particle.DripParticle;
import com.nethermaysquake.goop.client.particle.PuddleParticle;
import com.nethermaysquake.goop.client.particle.SplatterParticle;
import com.nethermaysquake.goop.data.FinalGoopData;
import com.nethermaysquake.goop.particle.ParticleEffects;
import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.common.MinecraftForge;
import org.joml.Vector3f;

/** Client setup of the built-in Goop port. */
public final class GoopClient {
   private GoopClient() {
   }

   public static void init(IEventBus modBus) {
      modBus.addListener(GoopClient::registerParticleProviders);
      modBus.addListener(GoopClient::registerReloadListeners);
      MinecraftForge.EVENT_BUS.addListener(GoopClient::onLoggedOut);
   }

   private static void registerParticleProviders(RegisterParticleProvidersEvent event) {
      event.registerSpriteSet(ParticleEffects.SPLATTER.get(), SplatterParticle.Factory::new);
      event.registerSpriteSet(ParticleEffects.PUDDLE.get(), PuddleParticle.Factory::new);
      event.registerSpriteSet(ParticleEffects.DRIP.get(), DripParticle.Factory::new);
   }

   private static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
      event.registerReloadListener(new EmitterManager());
   }

   private static void onLoggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
      PuddleParticle.removeAll();
      Goop.CLIENT_ONLY = true;
   }

   public static void onEntityDamage(int entityId, ResourceLocation damageTypeId, float amount) {
      Minecraft client = Minecraft.getInstance();
      if (client.level != null && client.level.getEntity(entityId) instanceof LivingEntity living) {
         EmitterManager.onDamage(living, damageType(client, damageTypeId), amount);
      }
   }

   public static void onEntityDeath(int entityId, ResourceLocation damageTypeId) {
      Minecraft client = Minecraft.getInstance();
      if (client.level != null && client.level.getEntity(entityId) instanceof LivingEntity living) {
         EmitterManager.onDeath(living, damageType(client, damageTypeId));
      }
   }

   public static void onEntityLand(int entityId, float fallDistance) {
      Minecraft client = Minecraft.getInstance();
      if (client.level != null && client.level.getEntity(entityId) instanceof LivingEntity living) {
         EmitterManager.onLand(living, fallDistance);
      }
   }

   private static Holder<DamageType> damageType(Minecraft client, ResourceLocation id) {
      ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, id);
      return client.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
              .getHolder(key)
              .map(holder -> (Holder<DamageType>) holder)
              .orElse(null);
   }

   public static int getColorOrCensor(FinalGoopData data) {
      return data.color();
   }

   public static int getColorOrCensor(int color, boolean mature) {
      return color;
   }

   public static Vector3f getColorOrCensorVec(FinalGoopData data) {
      float[] c = new Color(getColorOrCensor(data)).getColorComponents(new float[4]);
      return new Vector3f(c[0], c[1], c[2]);
   }
}
