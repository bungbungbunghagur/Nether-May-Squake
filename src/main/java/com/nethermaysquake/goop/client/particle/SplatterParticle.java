package com.nethermaysquake.goop.client.particle;

import com.nethermaysquake.goop.client.GoopClient;
import com.nethermaysquake.goop.data.FinalGoopData;
import com.nethermaysquake.goop.particle.PuddleParticleEffect;
import com.nethermaysquake.goop.particle.SplatterParticleEffect;
import com.nethermaysquake.goop.particle.WaterHandling;
import java.awt.Color;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

public class SplatterParticle extends TextureSheetParticle {
   protected final SpriteSet spriteProvider;
   final FinalGoopData data;
   final float rotSpeed;
   final ResourceLocation effectOverride;

   protected SplatterParticle(ClientLevel clientWorld, Vec3 pos, Vec3 vel, SpriteSet provider, FinalGoopData data, ResourceLocation effectOverride) {
      super(clientWorld, pos.x, pos.y, pos.z);
      this.spriteProvider = provider;
      this.data = data;
      this.quadSize = data.scale() - 1.25F * (data.scale() / 2.0F);
      this.rotSpeed = (this.random.nextFloat() - 0.5F) / 4.0F / this.quadSize;
      this.effectOverride = effectOverride;
      this.sprite = this.spriteProvider.get(this.random);
      this.gravity = 1.0F + this.quadSize / 2.0F;
      this.lifetime = 300;
      this.hasPhysics = true;
      int ci = GoopClient.getColorOrCensor(data);
      Color c = new Color(ci, (ci >> 24 & 0xFF) > 0);
      this.setColor((float)c.getRed() / 255.0F, (float)c.getGreen() / 255.0F, (float)c.getBlue() / 255.0F);
      this.alpha = (float)c.getAlpha() / 255.0F;
      if (vel.length() > 0.0) {
         this.setParticleSpeed(vel.x, vel.y, vel.z);
      } else {
         Vec3 dir = new Vec3(0.0, 0.0, (double)(this.random.nextFloat() / 2.0F)).yRot((float)Math.toRadians((double)(this.random.nextFloat() * 360.0F)));
         this.setParticleSpeed(dir.x, (double)(this.random.nextFloat() * 0.5F), dir.z);
      }
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public void tick() {
      super.tick();
      this.oRoll = this.roll;
      this.roll = this.roll + this.rotSpeed;
      if (this.level.getFluidState(new BlockPos((int)this.x, (int)this.y, (int)this.z)).is(FluidTags.LAVA)) {
         this.remove();
      }

      if (this.data.waterHandling() != WaterHandling.IGNORE) {
         if (this.level.isWaterAt(new BlockPos((int)this.x, (int)this.y, (int)this.z))) {
            switch (this.data.waterHandling()) {
               case REMOVE_PARTICLE:
                  this.remove();
                  break;
               case REPLACE_WITH_CLOUD_PARTICLE:
                  this.level
                     .addParticle(
                        new DustParticleOptions(GoopClient.getColorOrCensorVec(this.data), this.quadSize * 2.5F),
                        this.x,
                        this.y,
                        this.z,
                        (double)(this.random.nextFloat() * 0.1F),
                        (double)(this.random.nextFloat() * 0.1F),
                        (double)(this.random.nextFloat() * 0.1F)
                     );
                  this.remove();
            }
         }
      }
   }

   public void move(double dx, double dy, double dz) {
      if (this.hasPhysics && (dx != 0.0 || dy != 0.0 || dz != 0.0) && dx * dx + dy * dy + dz * dz < 10000.0) {
         Vec3 movement = new Vec3(dx, dy, dz);
         boolean collides = this.level.getBlockCollisions(null,
                 this.getBoundingBox().expandTowards(movement)).iterator().hasNext();
         if (collides) {
            this.processImpactSurface(movement);
         }
      }

      super.move(dx, dy, dz);
   }

   void processImpactSurface(Vec3 movement) {
      Vec3 pos = new Vec3(this.x, this.y, this.z);
      HitResult hit = this.level.clip(new ClipContext(pos, pos.add(movement), Block.VISUAL, Fluid.NONE, CollisionContext.empty()));
      if (!hit.getType().equals(Type.MISS) && hit instanceof BlockHitResult bHit) {
         this.placePuddle(bHit.getLocation().relative(bHit.getDirection().getOpposite(), 0.0), bHit.getDirection().getOpposite());
      } else {
         this.remove();
      }
   }

   void placePuddle(Vec3 pos, Direction dir) {
      HitResult hit = this.level
         .clip(new ClipContext(pos.relative(dir.getOpposite(), 0.2), pos.relative(dir, 16.0), Block.VISUAL, Fluid.NONE, CollisionContext.empty()));
      Vec3 correctedHitPos = (hit.getType().equals(Type.MISS) ? pos : hit.getLocation()).relative(dir.getOpposite(), 0.005);
      this.level.addParticle(new PuddleParticleEffect(this.data, dir.getOpposite()), correctedHitPos.x, correctedHitPos.y, correctedHitPos.z, 0.0, 0.0, 0.0);
      this.remove();
   }

   public static class Factory implements net.minecraft.client.particle.ParticleProvider<SplatterParticleEffect> {
      protected final SpriteSet spriteProvider;

      public Factory(SpriteSet spriteProvider) {
         this.spriteProvider = spriteProvider;
      }

      @Nullable
      public Particle createParticle(
         SplatterParticleEffect parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ
      ) {
         return new SplatterParticle(
            world,
            new Vec3(x, y, z),
            new Vec3(velocityX, velocityY, velocityZ),
            this.spriteProvider,
            parameters.data(),
            (ResourceLocation)parameters.effectOverride().orElse(null)
         );
      }
   }
}
