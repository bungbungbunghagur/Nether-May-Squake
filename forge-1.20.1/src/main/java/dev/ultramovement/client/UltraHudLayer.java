package dev.ultramovement.client;

import java.util.Locale;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import com.nethermaysquake.config.MovementConfig;
import com.offhandparry.arm.ArmType;
import com.offhandparry.client.ArmClientState;
import com.offhandparry.client.OffhandParryClient;
import dev.ultramovement.movement.ClientMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The ULTRAKILL HUD: viewmodel-style panels drawn in 3D space at the bottom left. In camera space
 * the whole panel sits at a fixed depth and angle, and the player's own movement drags it behind
 * like an object with weight: strafing shifts it sideways, jumping drags it down, and moving
 * forward or backwards pushes it closer or further in 3D. Turning the camera does not move it.
 * The panel holds the held-item section, the health and dash bars, and the arm exhaust meter in its
 * own box beside the bars, with an optional speedometer panel above. By default the hands stay in
 * front; a config toggle draws the HUD on top of them.
 */
public final class UltraHudLayer implements IGuiOverlay {
    private static final int MARGIN = 12;
    private static final int CORNER_RADIUS = 5;
    /** Width of the item, health/dash and speed panels. */
    private static final int COLUMN_WIDTH = 148;
    private static final int ITEM_PANEL_HEIGHT = 54;
    private static final int HELD_ICON_SIZE = 44;
    private static final int DURABILITY_WIDTH = 4;
    private static final int HEALTH_HEIGHT = 11;
    private static final int DASH_HEIGHT = 6;
    private static final int BAR_GAP = 4;
    private static final int BAR_PAD_X = 6;
    private static final int BAR_PAD_Y = 6;
    private static final int BAR_PANEL_HEIGHT = BAR_PAD_Y + HEALTH_HEIGHT + BAR_GAP + DASH_HEIGHT + BAR_PAD_Y;
    private static final int BAR_WIDTH = COLUMN_WIDTH - BAR_PAD_X * 2;
    private static final int ARM_GAP = 4;
    private static final int ARM_BOX_SIZE = BAR_PANEL_HEIGHT;
    private static final int ARM_ICON_SIZE = 25;
    private static final int SPEED_PANEL_HEIGHT = 24;
    private static final int SECTION_GAP = 3;
    private static final float SPEED_SCALE = 1.5F;
    private static final float COUNT_SCALE = 1.5F;

    /** How far in front of the camera the panel sits, in world units. Closer than any wall, behind the hands. */
    private static final float VIEW_DEPTH = 0.20F;
    /** Yaw of the panel: the left side is closest to the player and the right side angles forwards. */
    private static final float TILT_DEGREES = 34.0F;
    /** Fraction of the screen height the panel is pushed down from its top margin. */
    private static final float DOWN_SHIFT_FRACTION = 0.15F;

    private static final int PANEL_BG = 0x8C000000;
    private static final int HEALTH_TRACK = 0x73000000;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int DURABILITY_BACK = 0xA0000000;
    private static final int DASH_EMPTY_ALPHA = 0x55;

    private static final ResourceLocation FEEDBACKER_ICON =
            new ResourceLocation("ultramovement", "textures/hud/feedbacker_hud.png");
    private static final ResourceLocation KNUCKLEBLASTER_ICON =
            new ResourceLocation("ultramovement", "textures/hud/knuckleblaster_hud.png");
    private static final Matrix4f IDENTITY = new Matrix4f();

    // Movement inertia state in view space, in world units, updated every rendered frame.
    private static float lagX;
    private static float lagY;
    private static float lagZ;
    private static long lastFrameNanos;

    // World camera matrices kept for the pass that draws the HUD over the hands.
    private static final Matrix4f SNAPSHOT_PROJECTION = new Matrix4f();
    private static final Matrix4f SNAPSHOT_VIEW = new Matrix4f();
    private static boolean snapshotValid;

    /**
     * Plain GUI layer. The 3D HUD is drawn in {@link #onRenderLevelStage} or
     * {@link #renderOverlay}; this only holds the simple speedometer for when the ULTRAKILL HUD
     * itself is turned off.
     */
    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || minecraft.options.hideGui) {
            return;
        }
        MovementConfig config = MovementConfig.get();
        if (config.ultrakillHud || !config.speedometer) {
            return;
        }
        int barX = MARGIN;
        int barY = graphics.guiHeight() - 46;
        double blocksPerSecond = player.getDeltaMovement().horizontalDistance() * 20.0D;
        String speed = String.format(Locale.ROOT, "%.1f blocks/s", blocksPerSecond);
        graphics.drawString(minecraft.font, speed, barX, barY - 10, TEXT_COLOR, false);
    }

    /** GUI layer registered above everything: draws the HUD over the hands when the toggle is on. */
    public static IGuiOverlay overlayLayer() {
        return (gui, graphics, partialTick, screenWidth, screenHeight) -> renderOverlay();
    }

    /**
     * Draws the 3D HUD after the world and right before the hands, so the hands stay in front,
     * unless the always-on-top toggle is on: then the HUD is drawn in the GUI pass instead.
     */
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui
                || player.isSpectator() || minecraft.gameMode == null
                || minecraft.gameMode.getPlayerMode() == GameType.SPECTATOR
                || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        MovementConfig config = MovementConfig.get();
        if (!config.ultrakillHud) {
            return;
        }
        // The event projection carries vanilla's view bobbing and hurt shake: remove the bob so
        // the HUD stays still while the arm bounces with the walk.
        Matrix4f projection = withoutViewBob(new Matrix4f(event.getProjectionMatrix()), minecraft,
                event.getPartialTick());
        // 1.20.1 hands the listener the projection stack, not the camera view matrix: build the
        // real world-to-view rotation from the camera so the inertia never sees a bad matrix.
        Matrix4f view = new Matrix4f().rotation(
                event.getCamera().rotation().conjugate(new org.joml.Quaternionf()));
        updateInertia(view, player);
        if (config.hudAlwaysOnTop) {
            SNAPSHOT_PROJECTION.set(projection);
            SNAPSHOT_VIEW.set(view);
            snapshotValid = true;
            return;
        }
        snapshotValid = false;
        render3D(projection, view, minecraft, player, config);
    }

    /** Draws the HUD in the GUI pass, after the first-person hands have been drawn. */
    private static void renderOverlay() {
        if (!snapshotValid) {
            return;
        }
        snapshotValid = false;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }
        MovementConfig config = MovementConfig.get();
        if (!config.ultrakillHud || !config.hudAlwaysOnTop) {
            return;
        }
        render3D(SNAPSHOT_PROJECTION, SNAPSHOT_VIEW, minecraft, player, config);
    }

    /**
     * Removes vanilla's view bobbing from the projection matrix so the HUD does not bounce
     * together with the first-person arm while walking.
     */
    private static Matrix4f withoutViewBob(Matrix4f projection, Minecraft minecraft, float partialTick) {
        if (!minecraft.options.bobView().get() || !(minecraft.getCameraEntity() instanceof Player player)) {
            return projection;
        }
        float f = player.walkDist - player.walkDistO;
        float f1 = -(player.walkDist + f * partialTick);
        float f2 = Mth.lerp(partialTick, player.oBob, player.bob);
        PoseStack bob = new PoseStack();
        bob.translate(Mth.sin(f1 * (float) Math.PI) * f2 * 0.5F,
                -Math.abs(Mth.cos(f1 * (float) Math.PI) * f2), 0.0F);
        bob.mulPose(Axis.ZP.rotationDegrees(Mth.sin(f1 * (float) Math.PI) * f2 * 3.0F));
        bob.mulPose(Axis.XP.rotationDegrees(Math.abs(Mth.cos(f1 * (float) Math.PI - 0.2F) * f2) * 5.0F));
        return projection.mul(bob.last().pose().invert());
    }

    /**
     * Drags the panel behind the player's own movement only. Camera rotation is ignored: the lag
     * comes from world velocity mapped into camera space, so it is zero while standing still even
     * if the camera turns.
     */
    private static void updateInertia(Matrix4f viewMatrix, LocalPlayer player) {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastFrameNanos) / 1.0E9F, 0.001F, 0.1F);
        lastFrameNanos = now;
        var velocity = player.getDeltaMovement();
        if (!isFinite(viewMatrix)) {
            lagX = 0.0F;
            lagY = 0.0F;
            lagZ = 0.0F;
            return;
        }
        Vector3f viewVel = viewMatrix.transformDirection(
                new Vector3f((float) velocity.x, (float) velocity.y, (float) velocity.z));
        // Opposite to the direction of travel: move right and it trails left, jump and it drops,
        // move forward and it falls behind (closer to the player) instead of sliding down.
        float targetX = Mth.clamp(-viewVel.x * 0.026F, -0.015F, 0.015F);
        float targetY = Mth.clamp(-viewVel.y * 0.020F, -0.010F, 0.010F);
        float targetZ = Mth.clamp(-viewVel.z * 0.034F, -0.026F, 0.026F);
        float follow = 1.0F - (float) Math.exp(-dt * 7.0F);
        lagX += (targetX - lagX) * follow;
        lagY += (targetY - lagY) * follow;
        lagZ += (targetZ - lagZ) * follow;
    }

    private static void render3D(Matrix4f projection, Matrix4f viewMatrix, Minecraft minecraft,
            LocalPlayer player, MovementConfig config) {
        float m11 = projection.m11();
        float m00 = projection.m00();
        // NaN compares false with everything, so test for a usable value rather than for zero:
        // the first frames while a world loads carry a NaN projection and must draw nothing.
        if (!(Math.abs(m11) > 1.0E-5F) || !(Math.abs(m00) > 1.0E-5F) || !isFinite(projection)) {
            return;
        }
        int guiHeight = Math.max(1, minecraft.getWindow().getGuiScaledHeight());
        float halfHeight = VIEW_DEPTH / m11;
        float halfWidth = VIEW_DEPTH / m00;
        float scale = (2.0F * halfHeight) / guiHeight;

        // --- layout in HUD-local pixels, origin at the top left, y down ---
        boolean speedOn = config.speedometer;
        int speedY = 0;
        int itemY = speedOn ? SPEED_PANEL_HEIGHT + SECTION_GAP : 0;
        int barY = itemY + ITEM_PANEL_HEIGHT + SECTION_GAP;
        int armX = COLUMN_WIDTH + ARM_GAP;
        int totalHeight = barY + BAR_PANEL_HEIGHT;

        // --- placement in 3D: the panel sits in front of the camera, with the movement lag
        // applied as a real 3D offset so depth changes its size like an object in the world ---
        float leftX = -halfWidth + MARGIN * scale + lagX;
        float topY = halfHeight - (MARGIN + totalHeight) * scale - guiHeight * DOWN_SHIFT_FRACTION * scale + lagY;

        PoseStack panel = new PoseStack();
        panel.translate(leftX, topY, -VIEW_DEPTH + lagZ);
        panel.mulPose(Axis.YP.rotationDegrees(TILT_DEGREES));
        panel.scale(scale, -scale, scale);

        // The panel pose is already in camera (view) space: no camera rotation is applied to it,
        // so the HUD stays attached to the camera and only its own movement lag moves it.
        Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting previousSorting = RenderSystem.getVertexSorting();
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        modelView.mulPoseMatrix(panel.last().pose());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(projection), VertexSorting.DISTANCE_TO_ORIGIN);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Font font = minecraft.font;
        int dashColor = config.dashColor;
        int healthColor = config.healthColor;

        ItemStack held = player.getMainHandItem();
        int heldX = (COLUMN_WIDTH - HELD_ICON_SIZE) / 2;
        int heldY = itemY + (ITEM_PANEL_HEIGHT - HELD_ICON_SIZE) / 2;

        BufferBuilder quads = Tesselator.getInstance().getBuilder();
        quads.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // Rounded panels: speed on top, the item section, the health/dash bars, and the arm box
        // sitting beside the bars.
        if (speedOn) {
            roundedQuad(quads, 0, speedY, COLUMN_WIDTH, speedY + SPEED_PANEL_HEIGHT, CORNER_RADIUS, PANEL_BG);
        }
        roundedQuad(quads, 0, itemY, COLUMN_WIDTH, itemY + ITEM_PANEL_HEIGHT, CORNER_RADIUS, PANEL_BG);
        roundedQuad(quads, 0, barY, COLUMN_WIDTH, barY + BAR_PANEL_HEIGHT, CORNER_RADIUS, PANEL_BG);
        roundedQuad(quads, armX, barY, armX + ARM_BOX_SIZE, barY + ARM_BOX_SIZE, CORNER_RADIUS, PANEL_BG);

        int barX = BAR_PAD_X;
        boolean creative = player.isCreative();
        int healthY = barY + BAR_PAD_Y;
        String healthText = null;
        if (!creative) {
            float maxHealth = Math.max(1.0F, player.getMaxHealth());
            float health = Mth.clamp(player.getHealth(), 0.0F, maxHealth);
            int healthLeft = Math.round(health / maxHealth * 100.0F);
            healthText = Integer.toString(healthLeft);
            roundedQuad(quads, barX, healthY, barX + BAR_WIDTH, healthY + HEALTH_HEIGHT, 2.0F, HEALTH_TRACK);
            int fillWidth = Math.round(BAR_WIDTH * (health / maxHealth));
            if (fillWidth > 0) {
                roundedQuad(quads, barX, healthY, barX + fillWidth, healthY + HEALTH_HEIGHT, 2.0F, healthColor);
            }
        }

        int dashY = healthY + HEALTH_HEIGHT + BAR_GAP;
        if (config.dashEnabled && config.maxDashes > 0) {
            int maxDashes = config.maxDashes;
            int charges = Math.min(ClientMovement.getDashCharges(), maxDashes);
            float recharge = ClientMovement.getRechargeProgress();
            int gap = maxDashes > 5 ? 2 : 4;
            int segmentWidth = Math.max(4, (BAR_WIDTH - gap * (maxDashes - 1)) / maxDashes);
            int emptyColor = withAlpha(dashColor, DASH_EMPTY_ALPHA);
            for (int i = 0; i < maxDashes; i++) {
                int left = barX + i * (segmentWidth + gap);
                int right = left + segmentWidth;
                roundedQuad(quads, left, dashY, right, dashY + DASH_HEIGHT, 2.0F, emptyColor);
                float fill = i < charges ? 1.0F : (i == charges ? recharge : 0.0F);
                if (fill > 0.0F) {
                    int filledRight = left + Math.max(1, Math.round(segmentWidth * Math.min(1.0F, fill)));
                    roundedQuad(quads, left, dashY, filledRight, dashY + DASH_HEIGHT, 2.0F, dashColor);
                }
            }
        }

        // Held-item durability: a tall vertical bar beside the item panel.
        if (!held.isEmpty() && held.isDamageableItem()) {
            int durabilityX = COLUMN_WIDTH + ARM_GAP;
            roundedQuad(quads, durabilityX, itemY, durabilityX + DURABILITY_WIDTH, itemY + ITEM_PANEL_HEIGHT,
                    2.0F, DURABILITY_BACK);
            float left = 1.0F - (float) held.getDamageValue() / (float) Math.max(1, held.getMaxDamage());
            left = Mth.clamp(left, 0.0F, 1.0F);
            int fillHeight = Math.round(ITEM_PANEL_HEIGHT * left);
            if (fillHeight > 0) {
                int color = Mth.hsvToRgb(left / 3.0F, 1.0F, 1.0F) | 0xFF000000;
                roundedQuad(quads, durabilityX, itemY + ITEM_PANEL_HEIGHT - fillHeight,
                        durabilityX + DURABILITY_WIDTH, itemY + ITEM_PANEL_HEIGHT, 2.0F, color);
            }
        }
        drawQuads(quads);

        // Arm exhaust meter: the dark icon is the unfilled background, the bright icon fills it
        // from the bottom up. The two parts never overlap, so the bright icon is not darkened.
        boolean knuckle = ArmClientState.local().knuckleblaster();
        ResourceLocation icon = knuckle ? KNUCKLEBLASTER_ICON : FEEDBACKER_ICON;
        int iconX = armX + (ARM_BOX_SIZE - ARM_ICON_SIZE) / 2;
        int iconY = barY + (ARM_BOX_SIZE - ARM_ICON_SIZE) / 2;
        double punch = Mth.clamp(OffhandParryClient.getExhaustion(), 0.0D, ArmType.EXHAUSTION_MAX);
        drawIcon(buffers, icon, iconX, iconY, ARM_ICON_SIZE, (float) (punch / ArmType.EXHAUSTION_MAX));
        buffers.endBatch();

        // One big icon that changes to the item the player is holding.
        if (!held.isEmpty()) {
            renderItem(minecraft, player, held, heldX, heldY, HELD_ICON_SIZE, panel.last().pose(), scale, buffers);
        }

        // Texts: health percentage inside the health bar, held item count and speedometer.
        if (healthText != null) {
            float hpScale = 0.8F;
            drawText(buffers, font, healthText, BAR_PAD_X + 3.0F,
                    healthY + (HEALTH_HEIGHT - font.lineHeight * hpScale) / 2.0F,
                    hpScale, TEXT_COLOR, true);
        }
        if (!held.isEmpty()) {
            boolean block = held.getItem() instanceof BlockItem;
            if (block || held.getCount() > 1) {
                String count = "x" + held.getCount();
                float textWidth = font.width(count) * COUNT_SCALE;
                float countX = COLUMN_WIDTH - 8.0F - textWidth;
                float countY = itemY + ITEM_PANEL_HEIGHT - 5.0F - font.lineHeight * COUNT_SCALE;
                drawText(buffers, font, count, countX, countY, COUNT_SCALE, TEXT_COLOR, true);
            }
        }
        if (speedOn) {
            double blocksPerSecond = player.getDeltaMovement().horizontalDistance() * 20.0D;
            String speed = String.format(Locale.ROOT, "Speed: %.0f b/s", blocksPerSecond);
            float textWidth = font.width(speed) * SPEED_SCALE;
            float textHeight = font.lineHeight * SPEED_SCALE;
            drawText(buffers, font, speed, (COLUMN_WIDTH - textWidth) / 2.0F,
                    speedY + (SPEED_PANEL_HEIGHT - textHeight) / 2.0F, SPEED_SCALE, TEXT_COLOR, true);
        }
        buffers.endBatch();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(previousProjection, previousSorting);
    }

    private static void quad(BufferBuilder builder, float x0, float y0, float x1, float y1, int argb) {
        builder.vertex(IDENTITY, x0, y0, 0.0F).color(argb).endVertex();
        builder.vertex(IDENTITY, x0, y1, 0.0F).color(argb).endVertex();
        builder.vertex(IDENTITY, x1, y1, 0.0F).color(argb).endVertex();
        builder.vertex(IDENTITY, x1, y0, 0.0F).color(argb).endVertex();
    }

    /** A filled rectangle with rounded corners, built from a cross of quads and four corner arcs. */
    private static void roundedQuad(BufferBuilder builder, float x0, float y0, float x1, float y1,
            float radius, int color) {
        float r = Math.min(radius, Math.min(x1 - x0, y1 - y0) / 2.0F);
        if (r <= 0.01F) {
            quad(builder, x0, y0, x1, y1, color);
            return;
        }
        // Middle cross.
        quad(builder, x0 + r, y0, x1 - r, y1, color);
        quad(builder, x0, y0 + r, x0 + r, y1 - r, color);
        quad(builder, x1 - r, y0 + r, x1, y1 - r, color);
        int slices = 4;
        float w = r / slices;
        for (int k = 0; k < slices; k++) {
            float depth = r - (k + 1) * w;
            float arc = Mth.sqrt(Math.max(0.0F, r * r - depth * depth));
            float dxa = k * w;
            float dxb = (k + 1) * w;
            // Top-left and top-right corners.
            quad(builder, x0 + dxa, y0 + r - arc, x0 + dxb, y0 + r, color);
            quad(builder, x1 - dxb, y0 + r - arc, x1 - dxa, y0 + r, color);
            // Bottom-left and bottom-right corners.
            quad(builder, x0 + dxa, y1 - r, x0 + dxb, y1 - r + arc, color);
            quad(builder, x1 - dxb, y1 - r, x1 - dxa, y1 - r + arc, color);
        }
    }

    private static void drawQuads(BufferBuilder builder) {
        BufferBuilder.RenderedBuffer mesh = builder.end();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(mesh);
    }

    /** True when every value in the matrix is a real number, so it can be used for drawing. */
    private static boolean isFinite(Matrix4f matrix) {
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                if (!Float.isFinite(matrix.get(column, row))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Draws the dark icon in the unfilled upper part and the full-bright icon in the filled lower
     * part. The two pieces do not overlap, so nothing darkens the bright icon.
     */
    private static void drawIcon(MultiBufferSource buffers, ResourceLocation texture, float x, float y,
            float size, float fillFraction) {
        // The text render type uses an unlit shader, so the icon keeps its true brightness. The
        // entity shaders in 1.20.1 apply diffuse lighting and darken a flat HUD quad.
        VertexConsumer consumer = buffers.getBuffer(RenderType.text(texture));
        float filled = Mth.clamp(fillFraction, 0.0F, 1.0F);
        float splitY = y + size * (1.0F - filled);
        float splitV = 1.0F - filled;
        if (filled < 1.0F) {
            texturedQuad(consumer, x, y, x + size, splitY, 0.30F, 0.30F, 0.30F, 1.0F, 0.0F, 0.0F, 1.0F, splitV);
        }
        if (filled > 0.0F) {
            texturedQuad(consumer, x, splitY, x + size, y + size, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, splitV, 1.0F, 1.0F);
        }
    }

    private static void texturedQuad(VertexConsumer consumer, float x0, float y0, float x1, float y1,
            float r, float g, float b, float a, float u0, float v0, float u1, float v1) {
        consumer.vertex(IDENTITY, x0, y0, 0.0F).color(r, g, b, a).uv(u0, v0)
                .uv2(LightTexture.FULL_BRIGHT).endVertex();
        consumer.vertex(IDENTITY, x0, y1, 0.0F).color(r, g, b, a).uv(u0, v1)
                .uv2(LightTexture.FULL_BRIGHT).endVertex();
        consumer.vertex(IDENTITY, x1, y1, 0.0F).color(r, g, b, a).uv(u1, v1)
                .uv2(LightTexture.FULL_BRIGHT).endVertex();
        consumer.vertex(IDENTITY, x1, y0, 0.0F).color(r, g, b, a).uv(u1, v0)
                .uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    /**
     * Renders one item upright at the given pixel size, using GUI item lights. The icon faces the
     * screen instead of lying on the tilted panel: a quad on the tilted plane turns away from the
     * GUI lights and comes out dark, as if it sat behind the translucent panel.
     */
    private static void renderItem(Minecraft minecraft, LocalPlayer player, ItemStack stack, float x, float y,
            float size, Matrix4f panelPose, float panelScale, MultiBufferSource.BufferSource buffers) {
        ItemRenderer itemRenderer = minecraft.getItemRenderer();
        BakedModel model = itemRenderer.getModel(stack, player.level(), player, 0);
        Vector3f center = panelPose.transformPosition(new Vector3f(x + size / 2.0F, y + size / 2.0F, 0.0F));
        // The bound model-view is the tilted panel, so swap it for a screen-parallel matrix while
        // this one item is drawn, then put the panel back.
        Matrix4f itemMatrix = new Matrix4f().translate(center.x, center.y, center.z)
                .scale(panelScale, -panelScale, panelScale)
                .scale(size, -size, size);
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        modelView.mulPoseMatrix(itemMatrix);
        RenderSystem.applyModelViewMatrix();
        boolean flat = !model.usesBlockLight();
        if (flat) {
            Lighting.setupForFlatItems();
        }
        itemRenderer.render(stack, ItemDisplayContext.GUI, false, new PoseStack(), buffers,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);
        buffers.endBatch();
        if (flat) {
            Lighting.setupFor3DItems();
        }
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static void drawText(MultiBufferSource buffers, Font font, String text, float x, float y,
            float scale, int color, boolean shadow) {
        PoseStack pose = new PoseStack();
        pose.translate(x, y, 0.0F);
        pose.scale(scale, scale, 1.0F);
        font.drawInBatch(text, 0.0F, 0.0F, color, shadow, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Mth.clamp(alpha, 0, 255) << 24);
    }
}
