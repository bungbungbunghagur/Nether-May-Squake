package com.nethermaysquake.goop.mixin;

import com.nethermaysquake.goop.network.EntityDamagePayload;
import com.nethermaysquake.goop.network.EntityDeathPayload;
import com.nethermaysquake.goop.network.EntityLandPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reports living entity damage, deaths and landings to nearby clients for Goop blood effects. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
   public LivingEntityMixin(EntityType<?> type, Level world) {
      super(type, world);
   }

   private static ResourceLocation nethermaysquake$damageTypeId(DamageSource source) {
      return source.typeHolder().unwrapKey().map(ResourceKey::location)
              .orElse(ResourceLocation.withDefaultNamespace("generic"));
   }

   @Inject(method = "hurt", at = @At("TAIL"))
   void nethermaysquake$goopOnDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
      if (this.level() instanceof ServerLevel level) {
         PacketDistributor.sendToPlayersNear(level, null, this.getX(), this.getY(), this.getZ(), 32.0,
                 new EntityDamagePayload(this.getId(), nethermaysquake$damageTypeId(source), amount));
      }
   }

   @Inject(method = "causeFallDamage", at = @At("HEAD"))
   void nethermaysquake$goopOnLand(float fallDistance, float damageMultiplier, DamageSource source,
           CallbackInfoReturnable<Boolean> cir) {
      if (this.level() instanceof ServerLevel level) {
         PacketDistributor.sendToPlayersNear(level, null, this.getX(), this.getY(), this.getZ(), 32.0,
                 new EntityLandPayload(this.getId(), fallDistance));
      }
   }

   @Inject(method = "die", at = @At("TAIL"))
   void nethermaysquake$goopOnDeath(DamageSource source, CallbackInfo ci) {
      if (this.level() instanceof ServerLevel level) {
         PacketDistributor.sendToPlayersNear(level, null, this.getX(), this.getY(), this.getZ(), 32.0,
                 new EntityDeathPayload(this.getId(), nethermaysquake$damageTypeId(source)));
      }
   }
}
