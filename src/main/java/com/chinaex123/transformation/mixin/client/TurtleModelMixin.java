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
