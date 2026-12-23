package dev.ultramovement;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

/** All custom sound events used by the movement systems. */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS, UltraMovement.NAMESPACE);

    public static final RegistryObject<SoundEvent> DASH = sound("dash");
    public static final RegistryObject<SoundEvent> JUMP = sound("jump");
    public static final RegistryObject<SoundEvent> WALL_JUMP = sound("wall_jump");
    public static final RegistryObject<SoundEvent> WALL_JUMP_MAX = sound("wall_jump_max");
    public static final RegistryObject<SoundEvent> SLIDE_LOOP = sound("slide_loop");
    /** Played when a slide stops in any way: letting go, jumping or hitting a wall. */
    public static final RegistryObject<SoundEvent> SLIDE_END = sound("slide_end");
    public static final RegistryObject<SoundEvent> WALL_SLIDE_LOOP = sound("wall_slide_loop");
    public static final RegistryObject<SoundEvent> SLAM_AIR = sound("slam_air");
    public static final RegistryObject<SoundEvent> SLAM_LAND = sound("slam_land");
    /** Touching down from a fall that was more than a step. */
    public static final RegistryObject<SoundEvent> LANDING = sound("landing");
    /** The boost a long jump spends its second dash charge on. */
    public static final RegistryObject<SoundEvent> LONG_JUMP = sound("long_jump");
    /** The dash meter running dry and letting gravity back in. */
    public static final RegistryObject<SoundEvent> OUT_OF_DASH = sound("out_of_dash");
    /** Blood healing. */
    public static final RegistryObject<SoundEvent> HP_GET = sound("hp_get");
    /** The player taking damage. */
    public static final RegistryObject<SoundEvent> HURT = sound("hurt");
    public static final RegistryObject<SoundEvent> ROBOT_JUMP = sound("robot_jump");
    public static final RegistryObject<SoundEvent> JARMO_JUMP = sound("jarmo_jump");
    /** The first dash bar refilling, the last one refilling, and every bar in between. */
    public static final RegistryObject<SoundEvent> DASH_REFILL_1 = sound("dash_refill_1");
    public static final RegistryObject<SoundEvent> DASH_REFILL_2 = sound("dash_refill_2");
    public static final RegistryObject<SoundEvent> DASH_REFILL_3 = sound("dash_refill_3");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(UltraMovement.id(name)));
    }

    public static void init(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
