package com.nethermaysquake.goop.client.particle;

import com.nethermaysquake.goop.client.GoopClient;
import com.nethermaysquake.goop.client.config.GoopClientConfig;
import com.nethermaysquake.goop.data.FinalGoopData;
import com.google.common.collect.ImmutableList.Builder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3f;

public abstract class SurfaceAlignedParticle extends TextureSheetParticle {
   protected final SpriteSet spriteProvider;
   final FinalGoopData data;
   final Direction up;
   final List<SurfaceAlignedParticle.Vertex> vertices;
   protected float deformation;

   protected SurfaceAlignedParticle(ClientLevel clientWorld, Vec3 pos, SpriteSet spriteProvider, FinalGoopData data, Direction up) {
      super(clientWorld, pos.x, pos.y, pos.z);
      this.lifetime = GoopClientConfig.INSTANCE.permanent ? Integer.MAX_VALUE : 200 + this.random.nextInt(100);
      this.spriteProvider = spriteProvider;
      this.data = data;
      this.up = up;
      this.sprite = spriteProvider.get(this.random);
      this.gravity = 0.0F;
      if (GoopClientConfig.INSTANCE.puddleRot) {
         this.roll = this.random.nextFloat() * 360.0F;
      }

      int ci = GoopClient.getColorOrCensor(data);
      Color c = new Color(ci, (ci >> 24 & 0xFF) > 0);
      this.setColor((float)c.getRed() / 255.0F, (float)c.getGreen() / 255.0F, (float)c.getBlue() / 255.0F);
      this.alpha = (float)c.getAlpha() / 255.0F;
      Builder<SurfaceAlignedParticle.Vertex> builder = new Builder();
      float subdivisions = this.isFancy() ? Math.max(data.scale(), 1.0F) : 1.0F;

      for (int vy = 0; (float)vy <= subdivisions; vy++) {
         for (int vx = 0; (float)vx <= subdivisions; vx++) {
            Vec3 vert;
            if (up.getAxis().isVertical()) {
               vert = new Vec3((double)((float)vx / subdivisions - 0.5F), 0.0, (double)((float)vy / subdivisions - 0.5F));
            } else {
               float x = (float)up.getStepX();
               float z = (float)up.getStepZ();
               vert = new Vec3((double)(z * (float)vx / subdivisions), (double)((float)vy / subdivisions), (double)(x * (float)vx / subdivisions));
            }

            vert = vert.add(new Vec3(up.step()).scale((double)(this.random.nextFloat() / 50.0F)));
            Vec2 uv = new Vec2(Mth.lerp((float)vx / subdivisions, this.getU0(), this.getU1()), Mth.lerp((float)vy / subdivisions, this.getV0(), this.getV1()));
            float maxDeform;
            if (up.getAxis().isVertical()) {
               maxDeform = (float)Math.pow((double)this.random.nextFloat(), 4.0) * 0.65F;
            } else {
               maxDeform = this.random.nextBoolean() ? this.random.nextFloat() * 0.2F * data.scale() : 0.0F;
            }

            builder.add(new SurfaceAlignedParticle.Vertex(vert, true, uv, maxDeform));
         }
      }

      this.vertices = builder.build();
   }

   public void render(VertexConsumer vertexConsumer, Camera camera, float delta) {
      boolean debug = GoopClientConfig.INSTANCE.debug && !Minecraft.getInstance().isPaused();
      if (!this.vertices.isEmpty()) {
         boolean fancy = this.isFancy();
         Vec3 camPos = camera.getPosition();
         float dx = (float)(Mth.lerp((double)delta, this.xo, this.x) - camPos.x());
         float dy = (float)(Mth.lerp((double)delta, this.yo, this.y) - camPos.y());
         float dz = (float)(Mth.lerp((double)delta, this.zo, this.z) - camPos.z());
         List<net.minecraft.world.phys.Vec3> verts = new ArrayList<>();
         this.vertices
            .forEach(
               ix -> verts.add(
                     ix.pos
                        .subtract(
                           new Vec3(
                              (double)((float)this.up.getStepZ() * 0.5F),
                              this.up.getAxis().isVertical() ? 0.0 : 0.5,
                              (double)((float)this.up.getStepX() * 0.5F)
                           )
                        )
                  )
            );

         for (int i = 0; i < verts.size(); i++) {
            Vec3 v = (Vec3)verts.get(i);
            v = v.xRot((float)this.up.getStepX() * this.roll);
            v = v.yRot((float)this.up.getStepY() * this.roll);
            v = v.zRot((float)this.up.getStepZ() * this.roll);
            v = v.scale((double)this.quadSize);
            verts.set(i, v.add((double)dx, (double)dy, (double)dz));
         }

         float targetSize = this.isFancy() ? Math.max(this.data.scale(), 1.0F) : 1.0F;
         int y = 1;

         for (int vi = 0; y < (int)targetSize + 1; vi++) {
            for (int x = 1; x < (int)targetSize + 1; vi++) {
               label84:
               if (!((float)vi + targetSize + 2.0F >= (float)verts.size())) {
                  Vec3[] faceVerts = new Vec3[]{
                     (Vec3)verts.get(vi),
                     (Vec3)verts.get((int)((float)vi + targetSize + 1.0F)),
                     (Vec3)verts.get((int)((float)vi + targetSize + 2.0F)),
                     (Vec3)verts.get(vi + 1)
                  };
                  boolean render = !fancy || this.vertices.get(vi).visible;
                  if (fancy && this.vertices.get(vi).visible && this.isProcessFancy()) {
                     Vec3 faceCenter = faceVerts[0];
                     faceCenter = faceCenter.add(faceVerts[1]);
                     faceCenter = faceCenter.add(faceVerts[2]);
                     faceCenter = faceCenter.add(faceVerts[3]);
                     faceCenter = faceCenter.scale(0.25);
                     Vec3 v = camPos.add(faceCenter);
                     render = this.isValidPos(v);
                     if (!render) {
                        this.vertices.get(vi).visible = false;
                        break label84;
                     }

                     if (this.data.deform() && !this.up.equals(Direction.UP)) {
                        faceVerts[0] = faceVerts[0].subtract(new Vec3(0.0, (double)(this.deformation * this.vertices.get(vi).maxDeform), 0.0));
                        faceVerts[1] = faceVerts[1]
                           .subtract(new Vec3(0.0, (double)(this.deformation * this.vertices.get((int)((float)vi + targetSize + 1.0F)).maxDeform), 0.0));
                        faceVerts[2] = faceVerts[2]
                           .subtract(new Vec3(0.0, (double)(this.deformation * this.vertices.get((int)((float)vi + targetSize + 2.0F)).maxDeform), 0.0));
                        faceVerts[3] = faceVerts[3].subtract(new Vec3(0.0, (double)(this.deformation * this.vertices.get(vi + 1).maxDeform), 0.0));
                     }

                     if (debug && this.age % 10 == 0) {
                        Vec3 vel = new Vec3(this.up.step()).scale(0.05F);
                        this.level
                           .addParticle(
                              ParticleTypes.FLAME, camPos.x + faceCenter.x(), camPos.y + faceCenter.y() + 0.1, camPos.z + faceCenter.z(), vel.x, vel.y, vel.z
                           );
                     }

                     if (GoopClientConfig.INSTANCE.wrapToEdges && this.data.scale() >= 2.0F) {
                        for (int i = 0; i < faceVerts.length; i++) {
                           Vec3 mv = faceVerts[i];
                           mv = mv.add(camPos);
                           if (!this.isValidPos(mv)) {
                              mv = this.moveToBlockEdge(mv);
                           }

                           faceVerts[i] = mv.subtract(camPos);
                        }
                     }
                  }

                  if (render) {
                     int brightness = this.getLightColor(delta);
                     vertexConsumer.addVertex((float)faceVerts[0].x(), (float)faceVerts[0].y(), (float)faceVerts[0].z())
                        .setUv(this.vertices.get(vi).uv.x, this.vertices.get(vi).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     vertexConsumer.addVertex((float)faceVerts[1].x(), (float)faceVerts[1].y(), (float)faceVerts[1].z())
                        .setUv(this.vertices.get((int)((float)vi + targetSize + 1.0F)).uv.x, this.vertices.get((int)((float)vi + targetSize + 1.0F)).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     vertexConsumer.addVertex((float)faceVerts[2].x(), (float)faceVerts[2].y(), (float)faceVerts[2].z())
                        .setUv(this.vertices.get((int)((float)vi + targetSize + 2.0F)).uv.x, this.vertices.get((int)((float)vi + targetSize + 2.0F)).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     vertexConsumer.addVertex((float)faceVerts[3].x(), (float)faceVerts[3].y(), (float)faceVerts[3].z())
                        .setUv(this.vertices.get(vi + 1).uv.x, this.vertices.get(vi + 1).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     vertexConsumer.addVertex((float)faceVerts[3].x(), (float)faceVerts[3].y(), (float)faceVerts[3].z())
                        .setUv(this.vertices.get(vi + 1).uv.x, this.vertices.get(vi + 1).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     vertexConsumer.addVertex((float)faceVerts[2].x(), (float)faceVerts[2].y(), (float)faceVerts[2].z())
                        .setUv(this.vertices.get((int)((float)vi + targetSize + 2.0F)).uv.x, this.vertices.get((int)((float)vi + targetSize + 2.0F)).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     vertexConsumer.addVertex((float)faceVerts[1].x(), (float)faceVerts[1].y(), (float)faceVerts[1].z())
                        .setUv(this.vertices.get((int)((float)vi + targetSize + 1.0F)).uv.x, this.vertices.get((int)((float)vi + targetSize + 1.0F)).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     vertexConsumer.addVertex((float)faceVerts[0].x(), (float)faceVerts[0].y(), (float)faceVerts[0].z())
                        .setUv(this.vertices.get(vi).uv.x, this.vertices.get(vi).uv.y)
                        .setColor(this.rCol, this.gCol, this.bCol, this.alpha)
                        .setLight(brightness);
                     if (debug && this.age % 9 == 0) {
                        for (Vec3 vertex : faceVerts) {
                           this.level
                              .addParticle(
                                 new DustParticleOptions(new Vector3f((float)x / targetSize, (float)y / targetSize, 0.0F), 0.5F),
                                 camPos.x + vertex.x(),
                                 camPos.y + vertex.y() + 0.1,
                                 camPos.z + vertex.z(),
                                 0.0,
                                 0.05,
                                 0.0
                              );
                        }
                     }
                  }
               }

               x++;
            }

            y++;
         }

         if (debug && this.age % 3 == 0) {
            this.level.addParticle(new DustParticleOptions(new Vector3f(1.0F, 1.0F, 1.0F), 1.0F), this.x, this.y, this.z, 0.0, 0.25, 0.0);
         }
      }
   }

   boolean isFancy() {
      return !GoopClientConfig.INSTANCE.fancy
         ? false
         : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(this.x, this.y, this.z) < 4096.0;
   }

   boolean isProcessFancy() {
      return this.isFancy() && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(this.x, this.y, this.z) < 1024.0;
   }

   boolean isValidPos(Vec3 pos) {
      HitResult hit = this.level.clip(new ClipContext(pos, pos.relative(this.up, 0.15F), Block.COLLIDER, Fluid.NONE, CollisionContext.empty()));
      if (!hit.getType().equals(Type.MISS)) {
         return false;
      } else {
         hit = this.level.clip(new ClipContext(pos, pos.relative(this.up.getOpposite(), 0.15F), Block.COLLIDER, Fluid.NONE, CollisionContext.empty()));
         return !hit.getType().equals(Type.MISS);
      }
   }

   public void tick() {
      super.tick();
      if (!this.isValidPos(new Vec3(this.x, this.y, this.z))) {
         this.remove();
      }

      if (this.data.deform()) {
         this.deformation = (float)this.age / (float)this.lifetime;
      }
   }

   private Vec3 moveToBlockEdge(Vec3 vert) {
      for (Axis axis : Axis.VALUES) {
         if (!axis.equals(this.up.getAxis())) {
            double floored = Math.floor(vert.get(axis));
            if (this.isValidPos(vert.with(axis, floored))) {
               vert = vert.with(axis, floored);
            } else {
               double ceiled = Math.ceil(vert.get(axis));
               if (this.isValidPos(vert.with(axis, ceiled))) {
                  vert = vert.with(axis, ceiled);
               }
            }
         }
      }

      if (!this.isValidPos(vert)) {
         Vec3 tmp = new Vec3(Math.floor(vert.x), Math.floor(vert.y), Math.floor(vert.z));
         tmp = tmp.with(this.up.getAxis(), vert.get(this.up.getAxis()));
         if (this.isValidPos(tmp)) {
            return tmp;
         }

         tmp = new Vec3(Math.ceil(vert.x), Math.ceil(vert.y), Math.ceil(vert.z));
         tmp = tmp.with(this.up.getAxis(), vert.get(this.up.getAxis()));
         if (this.isValidPos(tmp)) {
            return tmp;
         }
      }

      return vert;
   }

   protected int getLightColor(float tint) {
      BlockPos blockPos = BlockPos.containing(this.x, this.y, this.z);
      return LevelRenderer.getLightColor(this.level, blockPos);
   }

   static class Vertex {
      Vec3 pos;
      boolean visible;
      Vec2 uv;
      float maxDeform;

      public Vertex(Vec3 pos, boolean visible, Vec2 uv, float maxDeform) {
         this.pos = pos;
         this.visible = visible;
         this.uv = uv;
         this.maxDeform = maxDeform;
      }
   }
}
