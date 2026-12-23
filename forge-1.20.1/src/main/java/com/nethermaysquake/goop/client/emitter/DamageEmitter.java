package com.nethermaysquake.goop.client.emitter;

import com.nethermaysquake.goop.data.Calculatable;
import com.nethermaysquake.goop.data.ModularGoopData;
import com.nethermaysquake.goop.particle.PuddleParticleEffect;
import com.nethermaysquake.goop.particle.SplatterParticleEffect;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class DamageEmitter extends AbstractEmitter {
   public static final MapCodec<DamageEmitter> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
               EntityTypeReference.CODEC.listOf().optionalFieldOf("targets", List.of()).forGetter(emitter -> emitter.targets),
               ModularGoopData.CODEC.fieldOf("goop").forGetter(emitter -> emitter.goopData),
               DamageTypeReference.CODEC.listOf().optionalFieldOf("damage-types", List.of()).forGetter(emitter -> emitter.damageTypes),
               Calculatable.CODEC.optionalFieldOf("count", new Calculatable("clamp(damage, 1, 32)")).forGetter(emitter -> emitter.count),
               Calculatable.CODEC.optionalFieldOf("speed", new Calculatable("0")).forGetter(emitter -> emitter.speed),
               Codec.BOOL.optionalFieldOf("limitDamage", true).forGetter(emitter -> emitter.limitDamage)
            )
            .apply(instance, DamageEmitter::new)
   );
   public final List<DamageTypeReference> damageTypes;
   public final boolean limitDamage;

   public DamageEmitter(
      List<EntityTypeReference> targets,
      ModularGoopData goopData,
      List<DamageTypeReference> damageTypes,
      Calculatable count,
      Calculatable speed,
      boolean limitDamage
   ) {
      super(targets, goopData, count, speed);
      this.damageTypes = damageTypes;
      this.limitDamage = limitDamage;
   }

   @Override
   EmitterType getType() {
      return EmitterType.DAMAGE;
   }

   public void emit(LivingEntity entity, float amount) {
      RandomSource rand = entity.getRandom();
      Map<String, Float> vars = Map.of("damage", this.limitDamage ? Math.min(amount, entity.getMaxHealth()) : amount);
      float ccount = this.count.calculate(vars) * EmitterManager.bloodMultiplier();
      if (ccount < 1.0F) {
         HitResult hit = entity.level()
            .clip(new ClipContext(entity.position().add(0.0, 0.5, 0.0), entity.position().add(0.0, -1.0, 0.0), Block.COLLIDER, Fluid.NONE, entity));
         Vec3 hitPos = hit.getLocation();
         entity.level()
            .addParticle(new PuddleParticleEffect(this.goopData.calculate(vars), Direction.UP), hitPos.x(), hitPos.y() + 0.01, hitPos.z(), 0.0, 0.0, 0.0);
      } else {
         for (int i = 0; (float)i < ccount; i++) {
            Vec3 pos = entity.position()
               .add(
                  new Vec3(0.0, 0.0, 0.0)
                     .offsetRandom(rand, entity.getBbWidth())
                     .multiply(1.0, 0.0, 1.0)
                     .add(0.0, (double)(rand.nextFloat() * entity.getBbHeight()), 0.0)
               );
            Vec3 vel = new Vec3(0.0, 0.0, 0.0).offsetRandom(rand, this.speed.calculate(vars));
            entity.level().addParticle(new SplatterParticleEffect(this.goopData.calculate(vars), Optional.empty()), pos.x, pos.y, pos.z, vel.x, vel.y, vel.z);
         }
      }
   }
}
