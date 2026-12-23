package com.nethermaysquake.compat;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** 1.20.1 attribute modifiers are keyed by UUID instead of a ResourceLocation. */
public final class AttrCompat {
    private AttrCompat() {
    }

    public static UUID uuid(ResourceLocation id) {
        return UUID.nameUUIDFromBytes(id.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static AttributeModifier modifier(ResourceLocation id, double amount,
            AttributeModifier.Operation operation) {
        return new AttributeModifier(uuid(id), id.toString(), amount, operation);
    }

    public static boolean hasModifier(AttributeInstance instance, ResourceLocation id) {
        return instance != null && instance.getModifier(uuid(id)) != null;
    }

    public static void removeModifier(AttributeInstance instance, ResourceLocation id) {
        if (instance != null) {
            instance.removeModifier(uuid(id));
        }
    }
}
