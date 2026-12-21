package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.mixin.accessor.TargetGoalAccessor;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 目标选择持续期间的同类无视判定。
 * <p>
 * 生物已经盯上玩家后，若玩家切换为与该生物相同的形变且未处于敌意状态，
 * 立即放弃当前目标，避免变性后继续被同类追击。
 */
@Mixin(TargetGoal.class)
public abstract class TargetGoalTruceMixin {

    /**
     * 继续追击前检查当前目标是否应被无视。
     *
     * @param cir 返回回调，命中无视规则时清除目标并返回 false
     */
    @Inject(method = "canContinueToUse", at = @At("HEAD"), cancellable = true)
    private void transformation$dropIgnoredMorphTarget(CallbackInfoReturnable<Boolean> cir) {
        Mob mob = ((TargetGoalAccessor) (Object) this).transformation$mob();
        if (mob.getTarget() instanceof Player player && MorphTraits.shouldIgnoreTarget(mob, player)) {
            mob.setTarget(null);
            cir.setReturnValue(false);
        }
    }
}
