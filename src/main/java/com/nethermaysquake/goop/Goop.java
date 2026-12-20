package com.nethermaysquake.goop;

import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Built-in port of the Goop blood splatter library (MIT, by Absolutelyaya) to NeoForge 1.21.1.
 * Blood emitters are data driven under {@code assets/<namespace>/goop_emitters}.
 */
public final class Goop {
   public static final String MOD_ID = "goop";
   public static final Logger LOGGER = LoggerFactory.getLogger("nethermaysquake-goop");
   /** True until a server running this mod says it handles the emitters itself. */
   public static boolean CLIENT_ONLY = true;

   private Goop() {
   }

   public static ResourceLocation id(String path) {
      return path.contains(":") ? ResourceLocation.tryParse(path) : ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
   }
}
