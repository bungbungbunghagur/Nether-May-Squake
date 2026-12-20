package com.nethermaysquake.goop.client.config;

/** Default Goop visual settings, kept as constants in the built-in port. */
public final class GoopClientConfig {
   public static final GoopClientConfig INSTANCE = new GoopClientConfig();

   public final int goopCap = 420;
   public final boolean rainCleaning = true;
   public final boolean permanent = false;
   public final boolean puddleRot = true;
   public final boolean fancy = true;
   public final boolean wrapToEdges = false;
   public final int censorColor = -1100801;
   public final boolean debug = false;

   private GoopClientConfig() {
   }
}
