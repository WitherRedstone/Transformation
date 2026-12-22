package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.client.render.PreviewRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 界面预览浮动衰减。
 * <p>
 * 界面预览渲染时按体型衰减模型根节点的上下浮动幅度，如悦灵根节点的悬浮动画。
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    /** 被Mixin的目标渲染器所持的模型实例。 */
    @Shadow
    protected EntityModel<?> model;

    /** 每个模型实例根节点在默认姿态下的 y 值，记录于首次渲染、setupAnim 执行之前。 */
    @Unique
    private static final Map<HierarchicalModel<?>, Float> transformation$restRootY = new WeakHashMap<>();

    /**
     * 猫科形变可见隐身生物。
     * <p>
     * 只改本地渲染判定，不碰隐身效果的同步状态；本地玩家未形变或不是猫科时完全交回原版。
     *
     * @param entity 正在渲染的生物
     * @param cir    返回回调，命中猫科形变时写入 true
     */
    @Inject(method = "isBodyVisible", at = @At("HEAD"), cancellable = true)
    private void transformation$seeInvisible(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && MorphTraits.isFeline(MorphTraits.currentType(minecraft.player))
                && entity.isInvisible()) {
            cir.setReturnValue(true);
        }
    }

    /**
     * 在首次渲染时记录根节点默认高度。
     * <p>
     * 此时 setupAnim 还没执行，取到的 y 就是模型静止姿态的基准值，
     * 后续预览衰减都以它为原点计算。
     *
     * @param entity      当前渲染的生物
     * @param entityYaw   实体朝向
     * @param partialTicks 帧间时间比例
     * @param poseStack   姿态栈
     * @param buffer      渲染缓冲区
     * @param packedLight 打包的光照值
     * @param ci          注入回调
     */
    @Inject(method = "render", at = @At("HEAD"))
    private void transformation$captureRestRootY(LivingEntity entity, float entityYaw, float partialTicks,
                                                 PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (this.model instanceof HierarchicalModel<?> hierarchical && !transformation$restRootY.containsKey(hierarchical)) {
            transformation$restRootY.put(hierarchical, hierarchical.root().y);
        }
    }

    /**
     * 在 setupAnim 执行后按体型衰减根节点浮动幅度。
     * <p>
     * 未开启预览、系数为 0 或 1、模型非层级结构、以及没有基准高度时都不做改动；
     * 生效时把相对基准值的偏移乘以系数，保留原版姿态的形状只缩小幅度。
     *
     * @param entity      当前渲染的生物
     * @param entityYaw   实体朝向
     * @param partialTicks 帧间时间比例
     * @param poseStack   姿态栈
     * @param buffer      渲染缓冲区
     * @param packedLight 打包的光照值
     * @param ci          注入回调
     */
    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                    shift = At.Shift.AFTER
            )
    )
    private void transformation$dampPreviewBob(LivingEntity entity, float entityYaw, float partialTicks,
                                               PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        float factor = PreviewRenderState.bobFactor();
        if (factor <= 0.0F || factor >= 1.0F) {
            return;
        }
        if (!(this.model instanceof HierarchicalModel<?> hierarchical)) {
            return;
        }
        Float rest = transformation$restRootY.get(hierarchical);
        if (rest == null) {
            return;
        }
        ModelPart root = hierarchical.root();
        root.y = rest + (root.y - rest) * factor;
    }
}
