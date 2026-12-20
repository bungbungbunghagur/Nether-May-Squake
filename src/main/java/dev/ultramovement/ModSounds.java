package dev.ultramovement;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** All custom sound events used by the movement systems. */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, UltraMovement.NAMESPACE);

    public static final DeferredHolder<SoundEvent, SoundEvent> DASH = sound("dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMP = sound("jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_JUMP = sound("wall_jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_JUMP_MAX = sound("wall_jump_max");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDE_LOOP = sound("slide_loop");
    /** Played when a slide stops in any way: letting go, jumping or hitting a wall. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDE_END = sound("slide_end");
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_SLIDE_LOOP = sound("wall_slide_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLAM_AIR = sound("slam_air");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLAM_LAND = sound("slam_land");
    /** Touching down from a fall that was more than a step. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LANDING = sound("landing");
    /** The boost a long jump spends its second dash charge on. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LONG_JUMP = sound("long_jump");
    /** The dash meter running dry and letting gravity back in. */
    public static final DeferredHolder<SoundEvent, SoundEvent> OUT_OF_DASH = sound("out_of_dash");
    /** Blood healing. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HP_GET = sound("hp_get");
    /** The player taking damage. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HURT = sound("hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBOT_JUMP = sound("robot_jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> JARMO_JUMP = sound("jarmo_jump");
    /** The first dash bar refilling, the last one refilling, and every bar in between. */
    public static final DeferredHolder<SoundEvent, SoundEvent> DASH_REFILL_1 = sound("dash_refill_1");
    public static final DeferredHolder<SoundEvent, SoundEvent> DASH_REFILL_2 = sound("dash_refill_2");
    public static final DeferredHolder<SoundEvent, SoundEvent> DASH_REFILL_3 = sound("dash_refill_3");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(UltraMovement.id(name)));
    }

    public static void init(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
