package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.mixin.accessor.client.LivingEntityRendererInvoker;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.Locale;

/**
 * 第一人称形变手臂渲染。
 * <p>
 * 玩家处于形变状态时，从形变生物的渲染器取模型，自动找出手部对应的部件
 * 按空手姿态渲染，替代原版玩家手臂。部件按字段名反射查找，新增生物无需改代码；
 * 渲染时把部件枢轴对齐到玩家手臂枢轴，避免每类模型手写视角偏移。
 * 模型没有可用手部部件时返回 false，由调用方决定隐藏原版手臂。
 */
public final class MorphFirstPersonArm {

    private static final float FALLBACK_ARM_X = 5.0F;
    private static final float FALLBACK_ARM_Y = 2.0F;
    private static final float FALLBACK_ARM_Z = 0.0F;

    private MorphFirstPersonArm() {
    }

    /**
     * 渲染形变生物的第一人称手部。
     *
     * @param poseStack     当前姿态栈，已带原版手部视角变换
     * @param buffer        顶点缓冲来源
     * @param packedLight   打包光照值
     * @param dummy         形变生物假实体
     * @param renderer      形变生物对应的渲染器
     * @param arm           当前要渲染的手，左手或右手
     * @param playerArmPart 玩家模型对应手臂部件，用于取对齐枢轴，可为 null
     * @return 成功渲染手部模型返回 true，模型没有可用的手部部件返回 false
     */
    @SuppressWarnings("unchecked")
    public static boolean render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                 LivingEntity dummy, LivingEntityRenderer<?, ?> renderer, HumanoidArm arm,
                                 @Nullable ModelPart playerArmPart) {
        EntityModel<?> rawModel = renderer.getModel();
        if (rawModel == null) {
            return false;
        }
        EntityModel<LivingEntity> model = (EntityModel<LivingEntity>) rawModel;
        boolean attacking = dummy instanceof IronGolem golem
                ? golem.getAttackAnimationTick() > 0
                : dummy.attackAnim > 0.0F;
        model.attackTime = attacking ? dummy.attackAnim : 0.0F;
        model.riding = false;
        model.young = dummy.isBaby();
        model.prepareMobModel(dummy, 0.0F, 0.0F, 0.0F);
        model.setupAnim(dummy, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        ModelPart part = resolvePart(model, arm);
        if (part == null) {
            return false;
        }
        float originalXRot = part.xRot;
        float originalYRot = part.yRot;
        float originalZRot = part.zRot;
        float originalXScale = part.xScale;
        float originalYScale = part.yScale;
        float originalZScale = part.zScale;
        try {
            alignToPlayerArm(poseStack, part, arm, playerArmPart);
            if (!attacking) {
                part.xRot = 0.0F;
                part.yRot = 0.0F;
                part.zRot = 0.0F;
            }
            part.xScale = 1.0F;
            part.yScale = 1.0F;
            part.zScale = 1.0F;
            part.render(poseStack, buffer.getBuffer(renderLayerOf(renderer, dummy)), packedLight, OverlayTexture.NO_OVERLAY);
            return true;
        } finally {
            part.xRot = originalXRot;
            part.yRot = originalYRot;
            part.zRot = originalZRot;
            part.xScale = originalXScale;
            part.yScale = originalYScale;
            part.zScale = originalZScale;
        }
    }

    /**
     * 按字段名反射查找充当手部的模型部件。
     * <p>
     * 覆盖 ModelPart 单字段（rightArm / leftFrontLeg 等）与数组字段
     * （鱿鱼触手、烈焰人棒）。新增模型只要部件字段按原版命名即可自动识别，
     * 无需在本类加 instanceof 分支。
     *
     * @param model 形变生物模型
     * @param arm   当前要渲染的手
     * @return 手部部件，找不到返回 null
     */
    @Nullable
    private static ModelPart resolvePart(EntityModel<?> model, HumanoidArm arm) {
        String side = arm == HumanoidArm.LEFT ? "left" : "right";
        ModelPart best = null;
        int bestScore = -1;
        for (Class<?> cls = model.getClass(); cls != null && cls != Object.class; cls = cls.getSuperclass()) {
            for (Field field : cls.getDeclaredFields()) {
                if (field.getType() != ModelPart.class) {
                    continue;
                }
                String name = field.getName().toLowerCase(Locale.ROOT);
                if (!name.contains(side)) {
                    continue;
                }
                int score = partNameScore(name);
                if (score <= bestScore) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    ModelPart value = (ModelPart) field.get(model);
                    if (value != null) {
                        best = value;
                        bestScore = score;
                    }
                } catch (IllegalAccessException | RuntimeException ignored) {
                    // 字段不可访问时跳过，继续找下一候选
                }
            }
        }
        if (best != null) {
            return best;
        }
        return resolveArrayPart(model, arm);
    }

    /**
     * 给部件字段名打分，手臂优先于前腿，前腿优先于后腿。
     *
     * @param name 小写字段名
     * @return 分数，越高越适合当手，不适用返回 -1
     */
    private static int partNameScore(String name) {
        if (name.contains("arm")) {
            return 5;
        }
        if (name.contains("frontleg") || name.contains("front_leg")) {
            return 4;
        }
        if (name.contains("leg")) {
            return 3;
        }
        if (name.contains("hand") || name.contains("claw")) {
            return 2;
        }
        return -1;
    }

    /**
     * 处理以数组存放的手部部件：鱿鱼触手、烈焰人棒状部件。
     *
     * @param model 形变生物模型
     * @param arm   当前要渲染的手
     * @return 手部部件，找不到返回 null
     */
    @Nullable
    private static ModelPart resolveArrayPart(EntityModel<?> model, HumanoidArm arm) {
        for (Class<?> cls = model.getClass(); cls != null && cls != Object.class; cls = cls.getSuperclass()) {
            for (Field field : cls.getDeclaredFields()) {
                if (field.getType() != ModelPart[].class) {
                    continue;
                }
                String name = field.getName().toLowerCase(Locale.ROOT);
                if (!name.contains("tentacle") && !name.contains("upperbody") && !name.contains("arm")) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    ModelPart[] parts = (ModelPart[]) field.get(model);
                    if (parts == null || parts.length == 0) {
                        continue;
                    }
                    // 触手取任意一根，烈焰人取上半身棒状部件中靠外侧的一根
                    int index = name.contains("upperbody")
                            ? Math.min(10, parts.length - 1)
                            : (arm == HumanoidArm.LEFT ? 0 : parts.length - 1);
                    return parts[index];
                } catch (IllegalAccessException | RuntimeException ignored) {
                    // 继续找下一候选
                }
            }
        }
        return null;
    }

    /**
     * 把形变部件的枢轴对齐到玩家手臂枢轴。
     * <p>
     * 原版第一人称手臂把玩家模型的 rightArm/leftArm 部件直接渲染到已变换好的坐标栈上，
     * 部件自身的 x/y/z 枢轴会被 ModelPart.render 再叠加一次。形变生物的前腿、触手枢轴
     * 与玩家手臂完全不同，直接渲染会偏移；这里按两者枢轴差值平移坐标栈，
     * 使形变部件从玩家手臂的位置长出来，对所有模型通用，无需逐模型调偏移。
     *
     * @param poseStack     当前姿态栈
     * @param part          形变部件
     * @param arm           当前要渲染的手
     * @param playerArmPart 玩家模型对应手臂部件，可为 null
     */
    private static void alignToPlayerArm(PoseStack poseStack, ModelPart part, HumanoidArm arm,
                                         @Nullable ModelPart playerArmPart) {
        float targetX = playerArmPart != null ? playerArmPart.x
                : (arm == HumanoidArm.LEFT ? -FALLBACK_ARM_X : FALLBACK_ARM_X);
        float targetY = playerArmPart != null ? playerArmPart.y : FALLBACK_ARM_Y;
        float targetZ = playerArmPart != null ? playerArmPart.z : FALLBACK_ARM_Z;
        poseStack.translate(targetX - part.x, targetY - part.y, targetZ - part.z);
    }

    /**
     * 取形变生物渲染器自身使用的渲染层。
     * <p>
     * 走渲染器的图层选择而不是写死某种渲染类型，
     * 半透明、发光等特殊生物的手部贴图与本体保持一致的渲染方式。
     * getRenderType 通过访问器 mixin 调用。
     *
     * @param renderer 形变生物渲染器
     * @param dummy    形变生物假实体
     * @return 该生物本体使用的渲染层
     */
    @SuppressWarnings("rawtypes")
    private static RenderType renderLayerOf(LivingEntityRenderer renderer, LivingEntity dummy) {
        return ((LivingEntityRendererInvoker) renderer).transformation$invokeGetRenderType(dummy, true, false, false);
    }
}
