package com.nethermaysquake.goop.client.particle;

import com.nethermaysquake.goop.client.GoopClient;
import com.nethermaysquake.goop.client.config.GoopClientConfig;
import com.nethermaysquake.goop.data.FinalGoopData;
import com.nethermaysquake.goop.particle.DripParticleEffect;
import com.nethermaysquake.goop.particle.PuddleParticleEffect;
import com.nethermaysquake.goop.particle.WaterHandling;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Queue;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

public class PuddleParticle extends SurfaceAlignedParticle {
   static final Queue<PuddleParticle> GOOP_QUEUE = new ArrayDeque<>();
   private final float baseAlpha = this.alpha;
   private final int appearTicks;
   float rain;
   float lastScale;
   float curScale;

   protected PuddleParticle(ClientLevel clientWorld, Vec3 pos, SpriteSet spriteProvider, FinalGoopData data, Direction up) {
      super(clientWorld, pos, spriteProvider, data, up);
      this.quadSize = 0.0F;
      this.appearTicks = this.random.nextInt(2) + 3;
      GOOP_QUEUE.add(this);
      if (GOOP_QUEUE.size() > GoopClientConfig.INSTANCE.goopCap) {
         GOOP_QUEUE.remove().remove();
      }
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   @Override
   public void tick() {
      super.tick();
      this.lastScale = this.curScale;
      if (this.age <= this.appearTicks) {
         this.curScale = Mth.clampedLerp(0.0F, this.data.scale(), (float)this.age / (float)this.appearTicks);
      } else if (this.age >= this.lifetime - 60 && !GoopClientConfig.INSTANCE.permanent) {
         this.curScale = Mth.clampedLerp(this.data.scale(), this.data.scale() * 0.5F, (float)(this.age - (this.lifetime - 60)) / 60.0F);
         this.alpha = Mth.clampedLerp(this.baseAlpha, 0.0F, (float)(this.age - (this.lifetime - 60)) / 60.0F);
      } else if (GoopClientConfig.INSTANCE.rainCleaning
         && this.data.waterHandling() != WaterHandling.IGNORE
         && this.level.isRaining()
         && this.level.canSeeSky(new BlockPos((int)this.x, (int)this.y, (int)this.z))) {
         this.rain += 0.01F;
         this.curScale = Mth.clampedLerp(this.data.scale(), this.data.scale() * 1.25F, this.rain / 10.0F);
         this.alpha = Mth.clampedLerp(this.baseAlpha, 0.0F, this.rain / 10.0F);
         if (this.rain > 10.0F) {
            this.remove();
         }
      }

      if (this.data.drip() && this.up.equals(Direction.DOWN) && this.random.nextInt(120) == 0) {
         Vec3 pos = new Vec3(
            this.x + (double)(this.random.nextFloat() * this.quadSize) - (double)(this.quadSize / 2.0F),
            this.y,
            this.z + (double)(this.random.nextFloat() * this.quadSize) - (double)(this.quadSize / 2.0F)
         );
         HitResult hitUp = this.level.clip(new ClipContext(pos, pos.add(0.0, 0.05F, 0.0), Block.VISUAL, Fluid.NONE, CollisionContext.empty()));
         HitResult hitDown = this.level.clip(new ClipContext(pos, pos.add(0.0, -0.05F, 0.0), Block.VISUAL, Fluid.NONE, CollisionContext.empty()));
         if (!hitUp.getType().equals(Type.MISS) && hitDown.getType().equals(Type.MISS)) {
            this.level
               .addParticle(new DripParticleEffect(GoopClient.getColorOrCensor(this.data), 0.25F, this.data.mature()), pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
         }
      }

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
                        new DustParticleOptions(GoopClient.getColorOrCensorVec(this.data), this.quadSize),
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

   @Override
   public void render(VertexConsumer vertexConsumer, Camera camera, float delta) {
      this.quadSize = Mth.clampedLerp(this.lastScale, this.curScale, delta);
      super.render(vertexConsumer, camera, delta);
   }

   public void remove() {
      super.remove();
      GOOP_QUEUE.remove(this);
   }

   public static void removeAll() {
      new ArrayList<>(GOOP_QUEUE).forEach(PuddleParticle::remove);
   }

   public static class Factory implements net.minecraft.client.particle.ParticleProvider<PuddleParticleEffect> {
      protected final SpriteSet spriteProvider;

      public Factory(SpriteSet spriteProvider) {
         this.spriteProvider = spriteProvider;
      }

      @Nullable
      public Particle createParticle(
         PuddleParticleEffect parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ
      ) {
         return new PuddleParticle(world, new Vec3(x, y, z), this.spriteProvider, parameters.data(), parameters.up());
      }
   }
}
