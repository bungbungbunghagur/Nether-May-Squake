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

public record EntityDamagePayload(int entityId, ResourceLocation damageTypeId, float amount) implements CustomPacketPayload {
   public static final CustomPacketPayload.Type<EntityDamagePayload> TYPE =
           new CustomPacketPayload.Type<>(Goop.id("entity_damage"));
   public static final StreamCodec<RegistryFriendlyByteBuf, EntityDamagePayload> STREAM_CODEC = StreamCodec.composite(
           ByteBufCodecs.VAR_INT, EntityDamagePayload::entityId,
           ResourceLocation.STREAM_CODEC, EntityDamagePayload::damageTypeId,
           ByteBufCodecs.FLOAT, EntityDamagePayload::amount,
           EntityDamagePayload::new
   );

   @Override
   public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(EntityDamagePayload payload, IPayloadContext context) {
      if (FMLEnvironment.dist == Dist.CLIENT) {
         context.enqueueWork(() -> GoopClient.onEntityDamage(payload.entityId(), payload.damageTypeId(),
                 payload.amount()));
      }
   }
}
