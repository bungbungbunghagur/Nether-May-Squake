package dev.ultramovement.client;

import java.util.Locale;

import com.nethermaysquake.config.MovementConfig;
import dev.ultramovement.movement.ClientMovement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** ULTRAKILL-style health and dash bars in the lower left corner. */
public final class UltraHudLayer implements LayeredDraw.Layer {
    private static final int MARGIN = 12;
    private static final int MAX_BAR_WIDTH = 120;
    private static final int HEALTH_HEIGHT = 11;
    private static final int DASH_HEIGHT = 6;
    private static final int DASH_GAP = 4;

    private static final int HEALTH_BACK = 0x90180000;
    private static final int HEALTH_FILL = 0xFFFF1010;
    private static final int HEALTH_TEXT = 0xFFFFFFFF;
    private static final int DASH_EMPTY = 0x553C9BFF;
    private static final int DASH_FILL = 0xFF3C9BFF;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || minecraft.options.hideGui) {
            return;
        }
        MovementConfig config = MovementConfig.get();
        int guiHeight = graphics.guiHeight();
        int available = Math.max(40, graphics.guiWidth() / 2 - 91 - MARGIN * 2);
        int barWidth = Math.min(MAX_BAR_WIDTH, available);
        int barX = MARGIN;
        int barY = guiHeight - 46;

        if (config.speedometer) {
            double blocksPerSecond = player.getDeltaMovement().horizontalDistance() * 20.0D;
            String speed = String.format(Locale.ROOT, "%.1f blocks/s", blocksPerSecond);
            graphics.drawString(minecraft.font, speed, barX, barY - 10, HEALTH_TEXT, false);
        }

        if (!config.ultrakillHud) {
            return;
        }

        if (!player.isCreative()) {
            float maxHealth = Math.max(1.0F, player.getMaxHealth());
            float health = Mth.clamp(player.getHealth(), 0.0F, maxHealth);
            int fillWidth = Math.round(barWidth * (health / maxHealth));
            graphics.fill(barX, barY, barX + barWidth, barY + HEALTH_HEIGHT, HEALTH_BACK);
            if (fillWidth > 0) {
                graphics.fill(barX, barY, barX + fillWidth, barY + HEALTH_HEIGHT, HEALTH_FILL);
            }
            int shown = Math.round(health / maxHealth * 100.0F);
            graphics.drawString(minecraft.font, Integer.toString(shown), barX + 3,
                    barY + (HEALTH_HEIGHT - 8) / 2, HEALTH_TEXT, false);
        }

        int maxDashes = config.maxDashes;
        if (!config.dashEnabled || maxDashes <= 0) {
            return;
        }

        int charges = Math.min(ClientMovement.getDashCharges(), maxDashes);
        float recharge = ClientMovement.getRechargeProgress();
        int gap = maxDashes > 5 ? 2 : DASH_GAP;
        int segmentWidth = Math.max(4, (barWidth - gap * (maxDashes - 1)) / maxDashes);
        int dashY = barY + HEALTH_HEIGHT + 6;

        for (int i = 0; i < maxDashes; i++) {
            int left = barX + i * (segmentWidth + gap);
            int right = left + segmentWidth;
            graphics.fill(left, dashY, right, dashY + DASH_HEIGHT, DASH_EMPTY);

            float fill = i < charges ? 1.0F : (i == charges ? recharge : 0.0F);
            if (fill > 0.0F) {
                int filledRight = left + Math.max(1, Math.round(segmentWidth * Math.min(1.0F, fill)));
                graphics.fill(left, dashY, filledRight, dashY + DASH_HEIGHT, DASH_FILL);
            }
        }
    }
}
