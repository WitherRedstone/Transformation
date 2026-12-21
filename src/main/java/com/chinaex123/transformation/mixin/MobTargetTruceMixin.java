package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 生物锁定目标时的同类免战过滤。
 * <p>
 * 在 Mob.setTarget 入口过滤目标：目标是形变成同类且未处于敌意状态的玩家时改为清空目标。
 * 相比只拦 NearestAttackableTargetGoal，这一层对所有通过 setTarget 锁定目标的 AI 生效，
 * 包括 Brain 驱动的生物与其他模组的自定义索敌逻辑。
 */
@Mixin(Mob.class)
public abstract class MobTargetTruceMixin {

    /**
     * 过滤掉应被同类生物无视的形变玩家目标。
     *
     * @param target 生物准备设置的新目标
     * @return 应被无视时返回 null，否则原样返回
     */
    @ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
    private LivingEntity transformation$filterTruceTarget(LivingEntity target) {
        if (target instanceof Player player && MorphTraits.shouldIgnoreTarget((Mob) (Object) this, player)) {
            return null;
        }
        return target;
    }
}
