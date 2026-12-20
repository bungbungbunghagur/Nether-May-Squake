package com.nethermaysquake.client;

import com.nethermaysquake.net.DesolationConfirmedPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** The "are you sure?" popup shown before Desolation wakes a phase 2 Ethan. */
public final class DesolationConfirmClient {
    private DesolationConfirmClient() {
    }

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new ConfirmScreen(accepted -> {
            if (accepted) {
                PacketDistributor.sendToServer(new DesolationConfirmedPayload());
            }
            minecraft.setScreen(null);
        }, Component.literal("Desolation"),
                Component.literal("Are you sure? Ethan is in his prime now and is not how you knew him")));
    }
}
