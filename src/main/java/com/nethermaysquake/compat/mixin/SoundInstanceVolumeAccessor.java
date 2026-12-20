package com.nethermaysquake.compat.mixin;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the optional Belowland mixin lower the volume of its client-side sound loops. */
@Mixin(AbstractSoundInstance.class)
public interface SoundInstanceVolumeAccessor {
	@Accessor("volume")
	float nethermaysquake$getVolume();

	@Accessor("volume")
	void nethermaysquake$setVolume(float volume);
}
