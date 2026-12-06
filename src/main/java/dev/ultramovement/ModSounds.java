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
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_SLIDE_LOOP = sound("wall_slide_loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLAM_AIR = sound("slam_air");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLAM_LAND = sound("slam_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBOT_JUMP = sound("robot_jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> JARMO_JUMP = sound("jarmo_jump");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(UltraMovement.id(name)));
    }

    public static void init(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
