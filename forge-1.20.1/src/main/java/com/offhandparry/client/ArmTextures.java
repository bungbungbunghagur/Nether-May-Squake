package com.offhandparry.client;

import com.offhandparry.OffhandParry;
import com.offhandparry.arm.ArmType;

import net.minecraft.resources.ResourceLocation;

/** The arm skin files: one per arm, one per arm width. */
public final class ArmTextures {
	private ArmTextures() {
	}

	public static ResourceLocation of(ArmType arm, boolean slim) {
		return OffhandParry.id("textures/arm/" + arm.id() + (slim ? "_slim" : "_wide") + ".png");
	}
}
