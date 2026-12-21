package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.Transformation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 首次收录特效管理，纯客户端。
 * <p>
 * 生物首次被击杀时，它的模型化为半透明魂魄，从死亡位置直线飘向击杀者并逐渐缩小淡出。
 * 半透明由 GhostRenderState 配合 RenderTypeMixin 切换渲染类型，
 * 再通过着色器颜色调低整体透明度实现。
 */
public final class SoulGhostManager {

    /** 飘魂持续时长，单位为 tick。 */
    private static final int DURATION_TICKS = 30;
    /** 飘魂起始透明度。 */
    private static final float START_ALPHA = 0.78F;
    /** 飘魂结束时的透明度。 */
    private static final float END_ALPHA = 0.08F;
    /** 飘魂起始缩放。 */
    private static final float START_SCALE = 1.0F;
    /** 飘魂结束时的缩放。 */
    private static final float END_SCALE = 0.35F;

    /** 当前正在播放的飘魂特效列表。 */
    private static final List<Ghost> GHOSTS = new ArrayList<>();

    private SoulGhostManager() {
    }

    /**
     * 一条飘魂特效的运行时状态。
     */
    private static final class Ghost {

        /** 用于渲染的生物假实体，位置与朝向随特效推进更新。 */
        final LivingEntity dummy;

        /** 飘魂的起始世界坐标，即生物死亡位置。 */
        final Vec3 start;

        /** 目标玩家的实体 id。 */
        final int targetPlayerId;

        /** 已经播放的 tick 数。 */
        int age;

        /**
         * 创建一条飘魂特效。
         *
         * @param dummy          渲染用的生物假实体
         * @param start          起始世界坐标
         * @param targetPlayerId 目标玩家的实体 id
         */
        Ghost(LivingEntity dummy, Vec3 start, int targetPlayerId) {
            this.dummy = dummy;
            this.start = start;
            this.targetPlayerId = targetPlayerId;
        }
    }

    /**
     * 收到服务端特效包时调用，创建一条飘魂特效。
     * <p>
     * 世界未加载、实体类型不存在或假实体创建失败时跳过，
     * 创建失败会记一条日志便于排查数据包引用问题。
     *
     * @param entityTypeId  生物实体类型的资源 id
     * @param x             死亡位置 X 坐标
     * @param y             死亡位置 Y 坐标
     * @param z             死亡位置 Z 坐标
     * @param targetPlayerId 目标玩家的实体 id
     */
    public static void add(ResourceLocation entityTypeId, double x, double y, double z, int targetPlayerId) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entityTypeId).orElse(null);
        if (type == null) {
            return;
        }
        LivingEntity dummy = EntityDummyPool.create(type, level);
        if (dummy == null) {
            Transformation.LOGGER.warn("Soul effect skipped: cannot create dummy for {}", entityTypeId);
            return;
        }
        GHOSTS.add(new Ghost(dummy, new Vec3(x, y, z), targetPlayerId));
    }

    /**
     * 每客户端 tick 推进所有飘魂的寿命。
     * <p>
     * 世界未加载时清空列表；目标玩家离开或特效到期时移除条目，
     * 正常到期会在玩家位置生成吸收粒子。
     */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            GHOSTS.clear();
            return;
        }
        Iterator<Ghost> iterator = GHOSTS.iterator();
        while (iterator.hasNext()) {
            Ghost ghost = iterator.next();
            ghost.age++;
            ghost.dummy.tickCount++;
            boolean targetGone = !(level.getEntity(ghost.targetPlayerId) instanceof Player);
            if (ghost.age >= DURATION_TICKS || targetGone) {
                if (!targetGone) {
                    spawnAbsorbParticles(level, ghost);
                }
                iterator.remove();
            }
        }
    }

    /**
     * 在目标玩家胸口位置生成吸收粒子。
     *
     * @param level 当前客户端世界
     * @param ghost 刚结束的飘魂特效
     */
    private static void spawnAbsorbParticles(ClientLevel level, Ghost ghost) {
        Vec3 target = targetPoint(level, ghost.targetPlayerId);
        if (target == null) {
            return;
        }

        double centerY = target.y + 0.9D;
        ParticleOptions particle = ParticleTypes.SCULK_SOUL;
        for (int i = 0; i < 6; i++) {
            double ox = (level.random.nextDouble() - 0.5) * 0.5;
            double oy = (level.random.nextDouble() - 0.5) * 0.7;
            double oz = (level.random.nextDouble() - 0.5) * 0.5;
            level.addParticle(particle, target.x + ox, centerY + oy, target.z + oz, -ox * 0.6, -oy * 0.4 + 0.08, -oz * 0.6);
        }
    }

    /**
     * 计算魂魄在指定时刻的世界坐标。
     * <p>
     * 用平滑缓动从死亡位置直线飘向目标，不做上抛弧线，也不额外抬高高度；
     * 纵向严格按直线插值，只叠加幅度很小的水平摆动让飘动不僵硬。
     *
     * @param ghost    飘魂特效
     * @param target   目标玩家当前位置
     * @param progress 飘动进度，取值 0 到 1
     * @param age      当前年龄，单位为 tick，可含帧间小数
     * @return 该时刻的世界坐标
     */
    private static Vec3 positionAt(Ghost ghost, Vec3 target, float progress, float age) {
        float eased = progress * progress * (3.0F - 2.0F * progress);
        double x = Mth.lerp(eased, ghost.start.x, target.x);
        double y = Mth.lerp(eased, ghost.start.y, target.y);
        double z = Mth.lerp(eased, ghost.start.z, target.z);
        double sway = Math.sin(age * 0.55D) * 0.08D * (1.0F - progress);
        return new Vec3(x + sway, y, z + sway * 0.6D);
    }

    /**
     * 获取目标玩家当前的位置。
     *
     * @param level          当前客户端世界
     * @param targetPlayerId 目标玩家的实体 id
     * @return 玩家位置，玩家已离开时为 null
     */
    @Nullable
    private static Vec3 targetPoint(ClientLevel level, int targetPlayerId) {
        if (level.getEntity(targetPlayerId) instanceof Player player) {
            return player.position();
        }
        return null;
    }

    /**
     * 在世界渲染的实体阶段之后调用，绘制所有飘魂。
     * <p>
     * 按进度插值位置、透明度与缩放，让假实体面向移动方向，
     * 在 try / finally 中恢复着色器颜色与渲染状态，单条渲染失败只记日志跳过。
     *
     * @param event 关卡渲染阶段事件，提供相机、姿态栈与帧间时间
     */
    public static void render(RenderLevelStageEvent event) {
        if (GHOSTS.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = minecraft.renderBuffers().bufferSource();

        for (Ghost ghost : GHOSTS) {
            Vec3 target = targetPoint(level, ghost.targetPlayerId);
            if (target == null) {
                continue;
            }
            float age = ghost.age + partialTick;
            float progress = Mth.clamp(age / DURATION_TICKS, 0.0F, 1.0F);
            Vec3 pos = positionAt(ghost, target, progress, age);
            float alpha = Mth.lerp(progress, START_ALPHA, END_ALPHA);
            float scale = Mth.lerp(progress, START_SCALE, END_SCALE);

            // 面向移动方向
            double dx = target.x - ghost.start.x;
            double dz = target.z - ghost.start.z;
            float yaw = (float) (Mth.atan2(dx, dz) * (180.0F / Math.PI));
            LivingEntity dummy = ghost.dummy;
            dummy.setPos(pos.x, pos.y, pos.z);
            dummy.xo = pos.x;
            dummy.yo = pos.y;
            dummy.zo = pos.z;
            dummy.setYRot(yaw);
            dummy.yRotO = yaw;
            dummy.yBodyRot = yaw;
            dummy.yBodyRotO = yaw;
            dummy.yHeadRot = yaw;
            dummy.yHeadRotO = yaw;
            dummy.setXRot(0.0F);

            EntityRenderer<? super LivingEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(dummy);
            poseStack.pushPose();
            try {
                poseStack.translate(pos.x - cameraPos.x, pos.y - cameraPos.y, pos.z - cameraPos.z);
                poseStack.scale(scale, scale, scale);
                GhostRenderState.begin(alpha);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
                renderer.render(dummy, yaw, partialTick, poseStack, buffer, LightTexture.FULL_BRIGHT);
                buffer.endBatch();
            } catch (Throwable throwable) {
                Transformation.LOGGER.warn("Failed to render soul ghost {}", dummy.getType(), throwable);
            } finally {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                GhostRenderState.end();
                poseStack.popPose();
            }
        }
    }

    /**
     * 清空所有正在播放的飘魂特效。
     */
    public static void clear() {
        GHOSTS.clear();
    }
}
