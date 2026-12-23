package com.nethermaysquake.compat;

import com.nethermaysquake.NetherMaySquake;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.minecraftforge.event.TickEvent.ServerTickEvent;

/**
 * Ultrakill Must Die worlds: mobs are twice as hard as Violent. They hit twice as hard, move and
 * swing half again as fast, and occasionally hop or sidestep so they are less predictable. No
 * permadeath; the hardcore spectator lock-out is removed in the server packet mixin.
 */
@Mod.EventBusSubscriber(modid = NetherMaySquake.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UltrakillDifficulty {
    private static final ResourceLocation DAMAGE_ID = NetherMaySquake.id("umd_mob_damage");
    private static final ResourceLocation SPEED_ID = NetherMaySquake.id("umd_mob_speed");
    private static final ResourceLocation ATTACK_SPEED_ID = NetherMaySquake.id("umd_mob_attack_speed");

    private UltrakillDifficulty() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent event) {
		if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) {
			return;
		}
        MinecraftServer server = event.getServer();
        for (ServerLevel level : server.getAllLevels()) {
            if (!level.getLevelData().isHardcore()) {
                continue;
            }
            // Attributes are transient, so re-checking every few ticks also covers reloads.
            if (level.getGameTime() % 5L != 0L) {
                continue;
            }
            long time = level.getGameTime();
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof Mob mob) || !mob.isAlive()) {
                    continue;
                }
                applyModifiers(mob);
                if ((time + mob.getId()) % 20L == 0L) {
                    addUnpredictability(mob, level);
                }
            }
        }
    }

    private static void applyModifiers(Mob mob) {
        AttributeInstance damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && !AttrCompat.hasModifier(damage, DAMAGE_ID)) {
            // +100% total: twice the damage of Violent.
            damage.addTransientModifier(AttrCompat.modifier(DAMAGE_ID, 1.0D,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !AttrCompat.hasModifier(speed, SPEED_ID)) {
            // +50% movement speed.
            speed.addTransientModifier(AttrCompat.modifier(SPEED_ID, 0.5D,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        AttributeInstance attackSpeed = mob.getAttribute(Attributes.ATTACK_SPEED);
        if (attackSpeed != null && !AttrCompat.hasModifier(attackSpeed, ATTACK_SPEED_ID)) {
            attackSpeed.addTransientModifier(AttrCompat.modifier(ATTACK_SPEED_ID, 0.5D,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static void addUnpredictability(Mob mob, ServerLevel level) {
        RandomSource random = mob.getRandom();
        LivingEntity target = mob.getTarget();
        if (mob.onGround() && random.nextInt(4) == 0) {
            // Sudden hop away from the usual path.
            double angle = random.nextDouble() * Math.PI * 2.0D;
            Vec3 dm = mob.getDeltaMovement();
            mob.setDeltaMovement(dm.x + Math.cos(angle) * 0.16D, 0.42D,
                    dm.z + Math.sin(angle) * 0.16D);
            mob.hurtMarked = true;
        } else if (target != null && random.nextInt(3) == 0) {
            // Quick side-step to break steady kiting.
            Vec3 to = target.position().subtract(mob.position());
            Vec3 side = new Vec3(-to.z, 0.0D, to.x);
            if (side.lengthSqr() > 1.0E-4D) {
                side = side.normalize().scale((random.nextBoolean() ? 1.0D : -1.0D) * 0.17D);
                Vec3 dm = mob.getDeltaMovement();
                mob.setDeltaMovement(dm.x + side.x, dm.y, dm.z + side.z);
                mob.hurtMarked = true;
            }
        }
    }
}
