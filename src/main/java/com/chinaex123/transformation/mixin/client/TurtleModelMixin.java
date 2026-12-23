package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.client.render.PlayerMorphDummies;
import net.minecraft.client.model.TurtleModel;
import net.minecraft.world.entity.animal.Turtle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 形变海龟陆地步态修正。
 */
@Mixin(TurtleModel.class)
public abstract class TurtleModelMixin {

    /**
     * 缩小形变海龟在陆地行走时的肢体摆动相位。
     *
     * @param limbSwing       原版肢体摆动相位
     * @param entity          海龟实体
     * @param limbSwingAmount 肢体摆动幅度
     * @param ageInTicks      实体年龄刻
     * @param netHeadYaw      头部水平角
     * @param headPitch       头部俯仰角
     * @return 修正后的肢体摆动相位
     */
    @ModifyVariable(
            method = "setupAnim(Lnet/minecraft/world/entity/animal/Turtle;FFFFF)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private float transformation$smoothMorphLandGait(float limbSwing, Turtle entity,
                                                     float limbSwingAmount, float ageInTicks,
                                                     float netHeadYaw, float headPitch) {
        if (entity == null || !PlayerMorphDummies.isMorphDummy(entity)) {
            return limbSwing;
        }
        if (entity.isInWater() || !entity.onGround()) {
            return limbSwing;
        }
        return limbSwing * 0.2F;
    }
}
