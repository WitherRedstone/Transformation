package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.client.ClientPayloadHandlers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.Map;

/**
 * 远古守卫者激光的客户端补画与气泡粒子。
 * <p>
 * 第三人称与其他玩家视角由假实体走 GuardianRenderer 绘制激光；
 * 第一人称补画自己的光束，并沿光束路径生成气泡粒子。
 */
public final class GuardianBeamRenderer {

    /** 原版守卫者激光纹理路径。 */
    private static final ResourceLocation GUARDIAN_BEAM_LOCATION =
            ResourceLocation.withDefaultNamespace("textures/entity/guardian_beam.png");
    /** 激光渲染层，使用纹理的裁剪不剔除模式。 */
    private static final RenderType BEAM_RENDER_TYPE = RenderType.entityCutoutNoCull(GUARDIAN_BEAM_LOCATION);

    private GuardianBeamRenderer() {
    }

    /**
     * 每客户端 tick 沿活跃激光生成气泡粒子，并清理目标已死亡的激光状态。
     */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        long now = minecraft.player == null ? 0L : minecraft.player.tickCount;
        for (Map.Entry<Integer, ClientPayloadHandlers.BeamState> entry
                : ClientPayloadHandlers.activeBeams(now).entrySet()) {
            Entity shooter = level.getEntity(entry.getKey());
            Entity target = level.getEntity(entry.getValue().targetId());
            if (!(target instanceof LivingEntity livingTarget) || !livingTarget.isAlive()) {
                ClientPayloadHandlers.clearBeam(entry.getKey());
                continue;
            }
            if (!(shooter instanceof Player livingShooter)) {
                continue;
            }
            float scale = Math.min((now - entry.getValue().startTick()) / (float) entry.getValue().durationTicks(), 1.0F);
            double dx = livingTarget.getX() - livingShooter.getX();
            double dy = livingTarget.getY(0.5) - livingShooter.getEyeY();
            double dz = livingTarget.getZ() - livingShooter.getZ();
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance < 1.0E-4D) {
                continue;
            }
            dx /= distance;
            dy /= distance;
            dz /= distance;
            double offset = level.random.nextDouble();
            int guard = 0;
            while (offset < distance && guard++ < 64) {
                offset += 1.8D - scale + level.random.nextDouble() * (1.7D - scale);
                level.addParticle(ParticleTypes.BUBBLE,
                        livingShooter.getX() + dx * offset,
                        livingShooter.getEyeY() + dy * offset,
                        livingShooter.getZ() + dz * offset,
                        0.0D, 0.0D, 0.0D);
            }
        }
    }

    /**
     * 第一人称时补画本地玩家自己的远古守卫者激光。
     * <p>
     * 只在第一人称绘制，避免第三人称假实体重复画两道光束。
     *
     * @param event 关卡渲染阶段事件
     */
    public static void renderFirstPerson(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || player.isInvisible()
                || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        ClientPayloadHandlers.BeamState beam =
                ClientPayloadHandlers.beamState(player.getId(), player.tickCount);
        if (beam == null) {
            return;
        }
        Entity targetEntity = level.getEntity(beam.targetId());
        if (!(targetEntity instanceof LivingEntity target) || !target.isAlive()) {
            ClientPayloadHandlers.clearBeam(player.getId());
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        Vec3 origin = player.getEyePosition(partialTick);
        Vec3 targetPos = target.getPosition(partialTick).add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 diff = targetPos.subtract(origin);
        float beamLength = (float) (diff.length() + 1.0D);
        Vec3 dir = diff.normalize();
        float pitch = (float) Math.acos(dir.y);
        float yaw = (float) Math.atan2(dir.z, dir.x);

        float elapsed = (player.tickCount - beam.startTick()) + partialTick;
        float scale = Math.min(elapsed / beam.durationTicks(), 1.0F);
        float f2 = elapsed * 0.5F % 1.0F;
        float f7 = elapsed * 0.05F * -1.5F;
        float sq = scale * scale;
        int red = 64 + (int) (sq * 191.0F);
        int green = 32 + (int) (sq * 191.0F);
        int blue = 128 - (int) (sq * 64.0F);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        try {
            poseStack.translate(origin.x - cameraPos.x, origin.y - cameraPos.y, origin.z - cameraPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(((float) (Math.PI / 2) - yaw) * (180.0F / (float) Math.PI)));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch * (180.0F / (float) Math.PI)));

            float f11 = (float) Math.cos(f7 + (float) (Math.PI * 3.0 / 4.0)) * 0.282F;
            float f12 = (float) Math.sin(f7 + (float) (Math.PI * 3.0 / 4.0)) * 0.282F;
            float f13 = (float) Math.cos(f7 + (float) (Math.PI / 4)) * 0.282F;
            float f14 = (float) Math.sin(f7 + (float) (Math.PI / 4)) * 0.282F;
            float f15 = (float) Math.cos(f7 + (float) (Math.PI * 5.0 / 4.0)) * 0.282F;
            float f16 = (float) Math.sin(f7 + (float) (Math.PI * 5.0 / 4.0)) * 0.282F;
            float f17 = (float) Math.cos(f7 + (float) (Math.PI * 7.0 / 4.0)) * 0.282F;
            float f18 = (float) Math.sin(f7 + (float) (Math.PI * 7.0 / 4.0)) * 0.282F;
            float f19 = (float) Math.cos(f7 + (float) Math.PI) * 0.2F;
            float f20 = (float) Math.sin(f7 + (float) Math.PI) * 0.2F;
            float f21 = (float) Math.cos(f7) * 0.2F;
            float f22 = (float) Math.sin(f7) * 0.2F;
            float f23 = (float) Math.cos(f7 + (float) (Math.PI / 2)) * 0.2F;
            float f24 = (float) Math.sin(f7 + (float) (Math.PI / 2)) * 0.2F;
            float f25 = (float) Math.cos(f7 + (float) (Math.PI * 3.0 / 2)) * 0.2F;
            float f26 = (float) Math.sin(f7 + (float) (Math.PI * 3.0 / 2)) * 0.2F;
            float f29 = -1.0F + f2;
            float f30 = beamLength * 2.5F + f29;

            VertexConsumer consumer = minecraft.renderBuffers().bufferSource().getBuffer(BEAM_RENDER_TYPE);
            PoseStack.Pose pose = poseStack.last();
            vertex(consumer, pose, f19, beamLength, f20, red, green, blue, 0.4999F, f30);
            vertex(consumer, pose, f19, 0.0F, f20, red, green, blue, 0.4999F, f29);
            vertex(consumer, pose, f21, 0.0F, f22, red, green, blue, 0.0F, f29);
            vertex(consumer, pose, f21, beamLength, f22, red, green, blue, 0.0F, f30);
            vertex(consumer, pose, f23, beamLength, f24, red, green, blue, 0.4999F, f30);
            vertex(consumer, pose, f23, 0.0F, f24, red, green, blue, 0.4999F, f29);
            vertex(consumer, pose, f25, 0.0F, f26, red, green, blue, 0.0F, f29);
            vertex(consumer, pose, f25, beamLength, f26, red, green, blue, 0.0F, f30);

            float f31 = player.tickCount % 2 == 0 ? 0.5F : 0.0F;
            vertex(consumer, pose, f11, beamLength, f12, red, green, blue, 0.5F, f31 + 0.5F);
            vertex(consumer, pose, f13, beamLength, f14, red, green, blue, 1.0F, f31 + 0.5F);
            vertex(consumer, pose, f17, beamLength, f18, red, green, blue, 1.0F, f31);
            vertex(consumer, pose, f15, beamLength, f16, red, green, blue, 0.5F, f31);
            minecraft.renderBuffers().bufferSource().endBatch(BEAM_RENDER_TYPE);
        } finally {
            poseStack.popPose();
        }
    }

    /**
     * 写入一个激光顶点，与原版 GuardianRenderer.vertex 一致。
     *
     * @param consumer 顶点消费者
     * @param pose     姿态栈当前姿态
     * @param x        顶点相对 X 坐标
     * @param y        顶点相对 Y 坐标
     * @param z        顶点相对 Z 坐标
     * @param red      红色分量
     * @param green    绿色分量
     * @param blue     蓝色分量
     * @param u        纹理 U 坐标
     * @param v        纹理 V 坐标
     */
    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, int red, int green, int blue, float u, float v) {
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(15728880)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
