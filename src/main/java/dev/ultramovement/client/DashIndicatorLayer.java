package dev.ultramovement.client;

import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.movement.ClientMovement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;

/** Small dash charge pips just above the crosshair. */
public final class DashIndicatorLayer implements LayeredDraw.Layer {
    private static final int PIP_WIDTH = 5;
    private static final int PIP_HEIGHT = 3;
    private static final int PIP_GAP = 2;
    private static final int EMPTY_COLOR = 0x603C9BFF;
    private static final int FILLED_COLOR = 0xFF3C9BFF;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.isSpectator()) {
            return;
        }
        MovementConfig config = MovementConfig.get();
        int max = config.maxDashes;
        if (!config.dashEnabled || max <= 0) {
            return;
        }

        int charges = ClientMovement.getDashCharges();
        float recharge = ClientMovement.getRechargeProgress();
        int centerX = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 - 16;
        int totalWidth = max * PIP_WIDTH + (max - 1) * PIP_GAP;
        int x = centerX - totalWidth / 2;

        for (int i = 0; i < max; i++) {
            int left = x + i * (PIP_WIDTH + PIP_GAP);
            int right = left + PIP_WIDTH;
            graphics.fill(left, y, right, y + PIP_HEIGHT, EMPTY_COLOR);

            float fill = i < charges ? 1.0f : (i == charges ? recharge : 0.0f);
            if (fill > 0.0f) {
                int filledRight = left + Math.max(1, Math.round(PIP_WIDTH * Math.min(1.0f, fill)));
                graphics.fill(left, y, filledRight, y + PIP_HEIGHT, FILLED_COLOR);
            }
        }
    }
}
