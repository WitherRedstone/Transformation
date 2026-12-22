package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.client.render.PlayerMorphDummies;
import com.chinaex123.transformation.mixin.accessor.client.BatModelAccessor;
import net.minecraft.client.model.BatModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.ambient.Bat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 形变蝙蝠落地姿态修正。
 * <p>
 * 原版蝙蝠倒挂休息时头部与身体会翻转并上移，玩家形变蝙蝠且落地休息时
 * 应正立站在地上，因此在 setupAnim 末尾把头与身体的俯仰归零、高度复位。
 * 只作用于形变假实体，不影响世界里的真实蝙蝠。
 */
@Mixin(BatModel.class)
public abstract class BatModelMixin {

    /**
     * 在动画计算结束后修正形变蝙蝠的落地姿态。
     *
     * @param entity          蝙蝠实体
     * @param limbSwing       肢体摆动相位
     * @param limbSwingAmount 肢体摆动幅度
     * @param ageInTicks      实体年龄，单位 tick
     * @param netHeadYaw      头部水平朝向
     * @param headPitch       头部俯仰角
     * @param ci              注入回调
     */
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/ambient/Bat;FFFFF)V", at = @At("TAIL"))
    private void transformation$standOnGround(Bat entity, float limbSwing, float limbSwingAmount,
                                              float ageInTicks, float netHeadYaw, float headPitch,
                                              CallbackInfo ci) {
        if (!entity.isResting() || !PlayerMorphDummies.isMorphDummy(entity)) {
            return;
        }
        BatModelAccessor accessor = (BatModelAccessor) this;
        ModelPart head = accessor.transformation$head();
        ModelPart body = accessor.transformation$body();
        head.xRot = 0.0F;
        head.y = 17.0F;
        body.xRot = 0.0F;
        body.y = 17.0F;
    }
}
