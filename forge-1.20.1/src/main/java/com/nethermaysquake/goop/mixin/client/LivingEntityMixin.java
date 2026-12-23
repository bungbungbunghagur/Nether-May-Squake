package com.nethermaysquake.goop.mixin.client;

import com.nethermaysquake.goop.Goop;
import com.nethermaysquake.goop.client.emitter.EmitterManager;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client-only servers: watches synced health drops so blood still splashes without the server mod. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
   @Shadow
   @Final
   private static EntityDataAccessor<Float> DATA_HEALTH_ID;

   @Unique
   float nethermaysquake$lastHealth;

   public LivingEntityMixin(EntityType<?> type, Level world) {
      super(type, world);
   }

   @Inject(method = "onSyncedDataUpdated", at = @At("HEAD"))
   void nethermaysquake$goopHealthSync(EntityDataAccessor<?> data, CallbackInfo ci) {
      if (!Goop.CLIENT_ONLY) {
         return;
      }
      if (data.equals(DATA_HEALTH_ID)) {
         float health = this.entityData.get(DATA_HEALTH_ID);
         float delta = this.nethermaysquake$lastHealth - health;
         this.nethermaysquake$lastHealth = health;
         if (delta <= 0.0F) {
            return;
         }
         this.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                 .getHolder(DamageTypes.GENERIC)
                 .ifPresent(value -> EmitterManager.onDamage((LivingEntity) (Object) this,
                         Holder.direct(value.value()), delta));
      }
   }
}
