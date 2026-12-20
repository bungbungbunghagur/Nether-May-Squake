package com.nethermaysquake.goop.network;

import com.nethermaysquake.goop.Goop;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ServerConnectionPayload() implements CustomPacketPayload {
   public static final CustomPacketPayload.Type<ServerConnectionPayload> TYPE =
           new CustomPacketPayload.Type<>(Goop.id("connect"));
   public static final StreamCodec<RegistryFriendlyByteBuf, ServerConnectionPayload> STREAM_CODEC =
           StreamCodec.unit(new ServerConnectionPayload());

   @Override
   public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(ServerConnectionPayload payload, IPayloadContext context) {
      context.enqueueWork(() -> Goop.CLIENT_ONLY = false);
   }
}
