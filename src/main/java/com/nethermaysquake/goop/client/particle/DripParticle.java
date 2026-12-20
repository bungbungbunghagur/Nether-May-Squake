package com.nethermaysquake.goop.client.particle;

import com.nethermaysquake.goop.client.GoopClient;
import com.nethermaysquake.goop.particle.DripParticleEffect;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.Color;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class DripParticle extends TextureSheetParticle {
   protected final SpriteSet spriteProvider;
   Vec3 curScale;
   Vec3 lastScale;
   float speed;
   float baseAlpha;

   protected DripParticle(ClientLevel world, Vec3 pos, SpriteSet spriteProvider, int color, float scale) {
      super(world, pos.x, pos.y - 0.25, pos.z);
      this.spriteProvider = spriteProvider;
      this.sprite = spriteProvider.get(this.random);
      this.lifetime = this.random.nextInt(30) + 20;
      this.curScale = new Vec3((double)(this.random.nextFloat() * scale * 0.33F), 0.0, (double)(this.random.nextFloat() * scale * 0.33F));
      this.lastScale = this.curScale;
      this.hasPhysics = true;
      this.alpha = 0.0F;
      this.speed = 1.5F + this.random.nextFloat() * 1.5F;
      Color c = new Color(color, (color >> 24 & 0xFF) > 0);
      this.setColor((float)c.getRed() / 255.0F, (float)c.getGreen() / 255.0F, (float)c.getBlue() / 255.0F);
      this.baseAlpha = (float)c.getAlpha() / 255.0F * 2.0F;
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public void tick() {
      super.tick();
      this.alpha = Math.min(Mth.lerp((float)this.age / (float)this.lifetime, this.baseAlpha, 0.0F), 1.0F);
      if (!this.onGround) {
         this.lastScale = this.curScale;
         this.curScale = new Vec3(this.curScale.x, Math.pow((double)((float)this.age / (float)this.lifetime), (double)this.speed) * 2.0, this.curScale.z);
      }
   }

   public void render(VertexConsumer vertexConsumer, Camera camera, float delta) {
      Vec3 camPos = camera.getPosition();
      Vec3 dir = new Vec3(this.x, this.y, this.z).subtract(camPos).normalize();
      float dx = (float)(Mth.lerp((double)delta, this.xo, this.x) - camPos.x());
      float dy = (float)(Mth.lerp((double)delta, this.yo, this.y) - camPos.y());
      float dz = (float)(Mth.lerp((double)delta, this.zo, this.z) - camPos.z());
      Vec3[] Vec3ds = new Vec3[]{new Vec3(-1.0, -2.0, 0.0), new Vec3(-1.0, 0.0, 0.0), new Vec3(1.0, 0.0, 0.0), new Vec3(1.0, -2.0, 0.0)};

      for (int k = 0; k < 4; k++) {
         Vec3ds[k] = Vec3ds[k]
            .yRot((float)Math.atan2(dir.x, dir.z))
            .multiply(this.lastScale.lerp(this.curScale, (double)delta))
            .add((double)dx, (double)dy, (double)dz);
      }

      int n = this.getLightColor(delta);
      vertexConsumer.addVertex((float)Vec3ds[0].x(), (float)Vec3ds[0].y(), (float)Vec3ds[0].z())
         .setUv(this.getU1(), this.getV1())
         .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
         .setLight(n);
      vertexConsumer.addVertex((float)Vec3ds[1].x(), (float)Vec3ds[1].y(), (float)Vec3ds[1].z())
         .setUv(this.getU1(), this.getV0())
         .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
         .setLight(n);
      vertexConsumer.addVertex((float)Vec3ds[2].x(), (float)Vec3ds[2].y(), (float)Vec3ds[2].z())
         .setUv(this.getU0(), this.getV0())
         .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
         .setLight(n);
      vertexConsumer.addVertex((float)Vec3ds[3].x(), (float)Vec3ds[3].y(), (float)Vec3ds[3].z())
         .setUv(this.getU0(), this.getV1())
         .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
         .setLight(n);
   }

   public static class Factory implements net.minecraft.client.particle.ParticleProvider<DripParticleEffect> {
      protected final SpriteSet spriteProvider;

      public Factory(SpriteSet spriteProvider) {
         this.spriteProvider = spriteProvider;
      }

      @Nullable
      public Particle createParticle(
         DripParticleEffect parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ
      ) {
         return new DripParticle(
            world, new Vec3(x, y, z), this.spriteProvider, GoopClient.getColorOrCensor(parameters.color(), parameters.mature()), parameters.scale()
         );
      }
   }
}
