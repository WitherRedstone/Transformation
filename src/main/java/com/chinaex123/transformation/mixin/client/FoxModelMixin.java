package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.client.render.PlayerMorphDummies;
import com.chinaex123.transformation.mixin.accessor.client.FoxModelAccessor;
import net.minecraft.client.model.FoxModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Fox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 狐狸形变假实体行走时尾巴左右摇摆，真实狐狸保持原版动画。
 */
@Mixin(FoxModel.class)
public abstract class FoxModelMixin {

    /**
     * 在原版 setupAnim 之后覆盖尾巴的左右摆动。
     * 尾巴是 body 的子部件，body 已绕 x 轴转 90 度，局部 z 轴才是世界竖直方向；
     * 写 yRot 会绕尾巴自身长轴拧，写 zRot 才是左右摆。
     *
     * @param entity       狐狸假实体
     * @param limbSwing    行走摆动相位
     * @param limbSwingAmount 行走摆动幅度
     * @param ageInTicks   实体年龄刻
     * @param netHeadYaw   头部水平角
     * @param headPitch    头部俯仰角
     * @param ci           注入回调
     */
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/animal/Fox;FFFFF)V", at = @At("TAIL"))
    private void transformation$swayTail(Fox entity, float limbSwing, float limbSwingAmount,
                                         float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        ModelPart tail = ((FoxModelAccessor) (Object) this).transformation$tail();
        boolean moving = PlayerMorphDummies.isMorphDummy(entity)
                && entity.onGround()
                && limbSwingAmount > 0.01F;
        tail.zRot = moving ? Mth.sin(ageInTicks * 0.6F) * 0.18F * Math.min(1.0F, limbSwingAmount) : 0.0F;
    }
}
