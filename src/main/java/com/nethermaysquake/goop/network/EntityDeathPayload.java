package com.nethermaysquake.goop.network;

import com.nethermaysquake.goop.Goop;
import com.nethermaysquake.goop.client.GoopClient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record EntityDeathPayload(int entityId, ResourceLocation damageTypeId) implements CustomPacketPayload {
   public static final CustomPacketPayload.Type<EntityDeathPayload> TYPE =
           new CustomPacketPayload.Type<>(Goop.id("entity_death"));
   public static final StreamCodec<RegistryFriendlyByteBuf, EntityDeathPayload> STREAM_CODEC = StreamCodec.composite(
           ByteBufCodecs.VAR_INT, EntityDeathPayload::entityId,
           ResourceLocation.STREAM_CODEC, EntityDeathPayload::damageTypeId,
           EntityDeathPayload::new
   );

   @Override
   public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(EntityDeathPayload payload, IPayloadContext context) {
      if (FMLEnvironment.dist == Dist.CLIENT) {
         context.enqueueWork(() -> GoopClient.onEntityDeath(payload.entityId(), payload.damageTypeId()));
      }
   }
}
