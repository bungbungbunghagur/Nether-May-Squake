package com.nethermaysquake.compat;

import java.util.List;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Only applies the belowland mixins when belowland is actually installed. */
public final class BelowlandMixinPlugin implements IMixinConfigPlugin {
    private static final boolean BELOWLAND = detectBelowland();

    private static boolean detectBelowland() {
        try {
            // Look for the class file as a resource instead of loading a belowland class here:
            // loading StardialEntity during mixin selection would pull in Entity and LivingEntity
            // before any mixin config is prepared, which makes every Entity/LivingEntity mixin
            // fail with MixinTargetAlreadyLoadedException.
            ClassLoader loader = BelowlandMixinPlugin.class.getClassLoader();
            return loader != null
                    && loader.getResource("com/lock/belowland/Belowland.class") != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return BELOWLAND;
    }

    @Override
    public void acceptTargets(java.util.Set<String> myTargets, java.util.Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
