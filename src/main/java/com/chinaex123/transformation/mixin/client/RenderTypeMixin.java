package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.client.render.GhostRenderState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 飘魂渲染类型切换。
 * <p>
 * 飘魂特效渲染期间，把生物模型常用的不透明渲染类型临时替换为半透明版本，
 * 再配合着色器的颜色调制实现整体半透明。未激活时不影响原版行为。
 */
@Mixin(RenderType.class)
public abstract class RenderTypeMixin {

    /**
     * 判断当前是否处于飘魂渲染状态。
     *
     * @return 飘魂特效激活时返回 true
     */
    private static boolean transformation$ghostActive() {
        return GhostRenderState.active();
    }

    /**
     * 替换单参数的 entityCutoutNoCull 渲染类型。
     *
     * @param location 贴图位置
     * @param cir      注入回调，用于返回半透明渲染类型
     */
    @Inject(method = "entityCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private static void transformation$ghostEntityCutoutNoCull(ResourceLocation location, CallbackInfoReturnable<RenderType> cir) {
        if (transformation$ghostActive()) {
            cir.setReturnValue(RenderType.entityTranslucentCull(location));
        }
    }

    /**
     * 替换带 outline 参数的 entityCutoutNoCull 渲染类型。
     *
     * @param location 贴图位置
     * @param outline  原版轮廓参数，此处不使用
     * @param cir      注入回调，用于返回半透明渲染类型
     */
    @Inject(method = "entityCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private static void transformation$ghostEntityCutoutNoCullOutline(ResourceLocation location, boolean outline, CallbackInfoReturnable<RenderType> cir) {
        if (transformation$ghostActive()) {
            cir.setReturnValue(RenderType.entityTranslucentCull(location));
        }
    }

    /**
     * 替换 entityCutout 渲染类型。
     *
     * @param location 贴图位置
     * @param cir      注入回调，用于返回半透明渲染类型
     */
    @Inject(method = "entityCutout(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private static void transformation$ghostEntityCutout(ResourceLocation location, CallbackInfoReturnable<RenderType> cir) {
        if (transformation$ghostActive()) {
            cir.setReturnValue(RenderType.entityTranslucentCull(location));
        }
    }

    /**
     * 替换 entityCutoutNoCullZOffset 渲染类型。
     *
     * @param location 贴图位置
     * @param cir      注入回调，用于返回半透明渲染类型
     */
    @Inject(method = "entityCutoutNoCullZOffset(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private static void transformation$ghostEntityCutoutNoCullZOffset(ResourceLocation location, CallbackInfoReturnable<RenderType> cir) {
        if (transformation$ghostActive()) {
            cir.setReturnValue(RenderType.entityTranslucentCull(location));
        }
    }

    /**
     * 替换 entitySolid 渲染类型为不带背面剔除的半透明版本。
     *
     * @param location 贴图位置
     * @param cir      注入回调，用于返回半透明渲染类型
     */
    @Inject(method = "entitySolid(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private static void transformation$ghostEntitySolid(ResourceLocation location, CallbackInfoReturnable<RenderType> cir) {
        if (transformation$ghostActive()) {
            cir.setReturnValue(RenderType.entityTranslucent(location));
        }
    }

    /**
     * 替换眼睛部位的渲染类型为自发光半透明版本。
     *
     * @param location 贴图位置
     * @param cir      注入回调，用于返回半透明渲染类型
     */
    @Inject(method = "eyes(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private static void transformation$ghostEyes(ResourceLocation location, CallbackInfoReturnable<RenderType> cir) {
        if (transformation$ghostActive()) {
            cir.setReturnValue(RenderType.entityTranslucentEmissive(location));
        }
    }

    /**
     * 替换盔甲渲染类型。
     *
     * @param location 贴图位置
     * @param cir      注入回调，用于返回半透明渲染类型
     */
    @Inject(method = "armorCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private static void transformation$ghostArmorCutoutNoCull(ResourceLocation location, CallbackInfoReturnable<RenderType> cir) {
        if (transformation$ghostActive()) {
            cir.setReturnValue(RenderType.entityTranslucentCull(location));
        }
    }
}
