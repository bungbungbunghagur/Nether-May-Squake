package dev.ultramovement.client;

import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.movement.ClientMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraft.util.Mth;

/** Small dash charge pips just above the crosshair. They fade out one second after refilling. */
public final class DashIndicatorLayer implements IGuiOverlay {
    private static final int PIP_WIDTH = 5;
    private static final int PIP_HEIGHT = 3;
    private static final int PIP_GAP = 2;
    private static final int EMPTY_COLOR = 0x603C9BFF;
    private static final int FILLED_COLOR = 0xFF3C9BFF;
    private static final long FULL_HOLD_MILLIS = 1000L;
    private static final long FADE_MILLIS = 500L;
    private static long fullSinceMillis = -1L;

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.isSpectator()) {
            return;
        }
        MovementConfig config = MovementConfig.get();
        int max = config.maxDashes;
        if (!config.showCrosshairDashBars || !config.dashEnabled || max <= 0) {
            fullSinceMillis = -1L;
            return;
        }

        int charges = ClientMovement.getDashCharges();
        float recharge = ClientMovement.getRechargeProgress();
        float alpha = 1.0F;
        long now = System.currentTimeMillis();
        if (charges >= max) {
            if (fullSinceMillis < 0L) {
                fullSinceMillis = now;
            }
            long elapsed = now - fullSinceMillis;
            if (elapsed >= FULL_HOLD_MILLIS + FADE_MILLIS) {
                return;
            }
            if (elapsed > FULL_HOLD_MILLIS) {
                alpha = 1.0F - (elapsed - FULL_HOLD_MILLIS) / (float) FADE_MILLIS;
            }
        } else {
            fullSinceMillis = -1L;
        }
        alpha = Mth.clamp(alpha, 0.0F, 1.0F);

        int centerX = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 - 16;
        int totalWidth = max * PIP_WIDTH + (max - 1) * PIP_GAP;
        int x = centerX - totalWidth / 2;
        int dashColor = config.dashColor;

        for (int i = 0; i < max; i++) {
            int left = x + i * (PIP_WIDTH + PIP_GAP);
            int right = left + PIP_WIDTH;
            graphics.fill(left, y, right, y + PIP_HEIGHT, withAlphaRole(dashColor, 0x60, alpha));

            float fill = i < charges ? 1.0f : (i == charges ? recharge : 0.0f);
            if (fill > 0.0f) {
                int filledRight = left + Math.max(1, Math.round(PIP_WIDTH * Math.min(1.0f, fill)));
                graphics.fill(left, y, filledRight, y + PIP_HEIGHT, withAlpha(dashColor, alpha));
            }
        }
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.round(((color >>> 24) & 0xFF) * alpha);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static int withAlphaRole(int color, int alpha, float fade) {
        int a = Math.round(alpha * fade);
        return (color & 0x00FFFFFF) | (a << 24);
    }
}
