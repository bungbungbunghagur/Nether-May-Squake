package com.nethermaysquake.goop.client.emitter;

import com.nethermaysquake.goop.data.Calculatable;
import com.nethermaysquake.goop.data.ModularGoopData;
import com.nethermaysquake.goop.particle.PuddleParticleEffect;
import com.nethermaysquake.goop.particle.SplatterParticleEffect;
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

public class LandingEmitter extends AbstractEmitter {
   public static final MapCodec<LandingEmitter> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
               EntityTypeReference.CODEC.listOf().optionalFieldOf("targets", List.of()).forGetter(emitter -> emitter.targets),
               ModularGoopData.CODEC.fieldOf("goop").forGetter(emitter -> emitter.goopData),
               Calculatable.CODEC.optionalFieldOf("count", new Calculatable("0")).forGetter(emitter -> emitter.count),
               Calculatable.CODEC.optionalFieldOf("speed", new Calculatable("0")).forGetter(emitter -> emitter.speed)
            )
            .apply(instance, LandingEmitter::new)
   );

   public LandingEmitter(List<EntityTypeReference> targets, ModularGoopData goopData, Calculatable count, Calculatable speed) {
      super(targets, goopData, count, speed);
   }

   @Override
   EmitterType getType() {
      return EmitterType.LANDING;
   }

   public void emit(LivingEntity entity, float amount) {
      RandomSource rand = entity.getRandom();
      Map<String, Float> vars = Map.of("fallDist", amount);
      float ccount = this.count.calculate(vars) * EmitterManager.bloodMultiplier();
      if (ccount < 1.0F) {
         HitResult hit = entity.level()
            .clip(new ClipContext(entity.position().add(0.0, 0.5, 0.0), entity.position().add(0.0, (double)(-amount), 0.0), Block.COLLIDER, Fluid.NONE, entity));
         Vec3 hitPos = hit.getLocation();
         entity.level()
            .addParticle(new PuddleParticleEffect(this.goopData.calculate(vars), Direction.UP), hitPos.x(), hitPos.y() + 0.01F, hitPos.z(), 0.0, 0.0, 0.0);
      } else {
         for (int i = 0; (float)i < ccount; i++) {
            Vec3 pos = entity.position();
            Vec3 vel = new Vec3(0.0, 0.0, 0.0).offsetRandom(rand, this.speed.calculate(vars));
            entity.level().addParticle(new SplatterParticleEffect(this.goopData.calculate(vars), Optional.empty()), pos.x, pos.y, pos.z, vel.x, vel.y, vel.z);
         }
      }
   }
}
