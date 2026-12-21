package com.chinaex123.transformation.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.BlazeModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.LlamaModel;
import net.minecraft.client.model.OcelotModel;
import net.minecraft.client.model.PandaModel;
import net.minecraft.client.model.PigModel;
import net.minecraft.client.model.PolarBearModel;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.RavagerModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.SquidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * 第一人称形变手臂渲染。
 * <p>
 * 玩家处于形变状态时，从形变生物的渲染器取模型，挑出手部对应的部件
 * 按空手姿态渲染，替代原版玩家手臂。思路与参考模组一致：
 * 人形模型取左右手臂，四足类取前腿，特殊体型单独指定部件与视角偏移。
 * 模型没有可用手部部件时返回 false，由调用方决定隐藏原版手臂。
 * 读取的模型部件字段由 accesstransformer.cfg 放开为 public。
 */
public final class MorphFirstPersonArm {

    private MorphFirstPersonArm() {
    }

    /**
     * 渲染形变生物的第一人称手部。
     *
     * @param poseStack   当前姿态栈，已带原版手部视角变换
     * @param buffer      顶点缓冲来源
     * @param packedLight 打包光照值
     * @param dummy       形变生物假实体
     * @param renderer    形变生物对应的渲染器
     * @param arm         当前要渲染的手，左手或右手
     * @return 成功渲染手部模型返回 true，模型没有可用的手部部件返回 false
     */
    @SuppressWarnings("unchecked")
    public static boolean render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                 LivingEntity dummy, LivingEntityRenderer<?, ?> renderer, HumanoidArm arm) {
        EntityModel<?> rawModel = renderer.getModel();
        if (rawModel == null) {
            return false;
        }
        EntityModel<LivingEntity> model = (EntityModel<LivingEntity>) rawModel;
        model.attackTime = 0.0F;
        model.riding = false;
        model.young = dummy.isBaby();
        model.setupAnim(dummy, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        ModelPart part = resolvePart(model, arm);
        if (part == null) {
            return false;
        }
        applyViewOffset(poseStack, model);
        part.xRot = 0.0F;
        ResourceLocation texture = textureOf(renderer, dummy);
        part.render(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(texture)), packedLight, OverlayTexture.NO_OVERLAY);
        return true;
    }

    /**
     * 按模型类型挑选充当手部的模型部件。
     *
     * @param model 形变生物模型
     * @param arm   当前要渲染的手
     * @return 手部部件，模型没有可用部件返回 null
     */
    private static ModelPart resolvePart(EntityModel<?> model, HumanoidArm arm) {
        if (model instanceof HumanoidModel<?> humanoid) {
            return arm == HumanoidArm.LEFT ? humanoid.leftArm : humanoid.rightArm;
        }
        if (model instanceof QuadrupedModel<?> quadruped) {
            return pickArm(arm, quadruped.leftFrontLeg, quadruped.rightFrontLeg);
        }
        if (model instanceof LlamaModel<?> llama) {
            return pickArm(arm, llama.leftFrontLeg, llama.rightFrontLeg);
        }
        if (model instanceof OcelotModel<?> ocelot) {
            return pickArm(arm, ocelot.leftFrontLeg, ocelot.rightFrontLeg);
        }
        if (model instanceof IllagerModel<?> illager) {
            return pickArm(arm, illager.leftArm, illager.rightArm);
        }
        if (model instanceof IronGolemModel<?> golem) {
            return pickArm(arm, golem.leftArm, golem.rightArm);
        }
        if (model instanceof SpiderModel<?> spider) {
            return pickArm(arm, spider.leftFrontLeg, spider.rightFrontLeg);
        }
        if (model instanceof RavagerModel ravager) {
            return pickArm(arm, ravager.leftFrontLeg, ravager.rightFrontLeg);
        }
        if (model instanceof SquidModel<?> squid) {
            return squid.tentacles.length > 0 ? squid.tentacles[0] : null;
        }
        if (model instanceof BlazeModel<?> blaze) {
            return blaze.upperBodyParts.length > 10 ? blaze.upperBodyParts[10] : null;
        }
        return null;
    }

    /**
     * 按左右手选择对应部件。
     *
     * @param arm  当前要渲染的手
     * @param left 左侧部件
     * @param right 右侧部件
     * @return 对应手部的部件
     */
    private static ModelPart pickArm(HumanoidArm arm, ModelPart left, ModelPart right) {
        return arm == HumanoidArm.LEFT ? left : right;
    }

    /**
     * 为不同模型类型补充视角偏移。
     * <p>
     * 各类模型的部件枢轴位置不一致，直接按玩家手臂的视角变换渲染会偏出屏幕或位置过低，
     * 这里参照同类实现按模型类型做少量平移与旋转，把前腿、触手等调整到视野下方。
     *
     * @param poseStack 当前姿态栈
     * @param model     形变生物模型
     */
    private static void applyViewOffset(PoseStack poseStack, EntityModel<?> model) {
        if (model instanceof PigModel<?>) {
            poseStack.translate(0.0D, 0.0D, 0.6D);
        } else if (model instanceof PolarBearModel<?>) {
            poseStack.translate(0.0D, 0.0D, 0.3D);
        } else if (model instanceof PandaModel<?>) {
            poseStack.translate(0.0D, -0.5D, 0.0D);
        } else if (model instanceof IronGolemModel<?>) {
            poseStack.translate(0.0D, 0.0D, -0.5D);
        } else if (model instanceof IllagerModel<?>) {
            poseStack.translate(0.0D, 0.5D, -0.3D);
        } else if (model instanceof BlazeModel<?>) {
            poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(-15.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-25.0F));
            poseStack.translate(0.0D, 0.0D, -0.25D);
        } else if (model instanceof SpiderModel<?>) {
            poseStack.mulPose(Axis.XN.rotationDegrees(15.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(15.0F));
        }
    }

    /**
     * 取形变生物的贴图位置。
     *
     * @param renderer 形变生物渲染器
     * @param dummy    形变生物假实体
     * @return 该生物使用的贴图位置
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ResourceLocation textureOf(LivingEntityRenderer renderer, LivingEntity dummy) {
        return renderer.getTextureLocation(dummy);
    }
}
