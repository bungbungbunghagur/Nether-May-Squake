package dev.ultramovement.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.MinecraftServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Hardcore worlds no longer lock a dead player into spectator mode. Respawn works like a normal
 * world; the hardcore flag now only means Ultrakill Must Die mob scaling.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Redirect(method = "handleClientCommand",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;isHardcore()Z"))
    private boolean ultramovement$noHardcoreSpectator(MinecraftServer server) {
        return false;
    }
}
