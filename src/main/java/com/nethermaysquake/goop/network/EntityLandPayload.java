package com.nethermaysquake.goop.network;

import com.nethermaysquake.goop.Goop;
import com.nethermaysquake.goop.client.GoopClient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record EntityLandPayload(int entityId, float fallDistance) implements CustomPacketPayload {
   public static final CustomPacketPayload.Type<EntityLandPayload> TYPE =
           new CustomPacketPayload.Type<>(Goop.id("entity_land"));
   public static final StreamCodec<RegistryFriendlyByteBuf, EntityLandPayload> STREAM_CODEC = StreamCodec.composite(
           ByteBufCodecs.VAR_INT, EntityLandPayload::entityId,
           ByteBufCodecs.FLOAT, EntityLandPayload::fallDistance,
           EntityLandPayload::new
   );

   @Override
   public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(EntityLandPayload payload, IPayloadContext context) {
      if (FMLEnvironment.dist == Dist.CLIENT) {
         context.enqueueWork(() -> GoopClient.onEntityLand(payload.entityId(), payload.fallDistance()));
      }
   }
}
