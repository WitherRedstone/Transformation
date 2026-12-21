package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.mixin.accessor.TargetGoalAccessor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 同类生物索敌忽略形变玩家。
 * <p>
 * 替换最近玩家搜索：跳过形变成同类生物且未处于敌意状态的玩家，
 * 继续在其余玩家中取最近的一个，不会因为最近玩家被忽略而漏掉更远的普通玩家。
 */
@Mixin(NearestAttackableTargetGoal.class)
public abstract class NearestAttackableTargetGoalTruceMixin {

    /**
     * 在玩家候选中跳过应被同类生物无视的形变玩家。
     *
     * @param level      生物所在世界
     * @param conditions 原版目标条件
     * @param source     发起索敌的生物
     * @param x          搜索中心 X 坐标
     * @param y          搜索中心 Y 坐标
     * @param z          搜索中心 Z 坐标
     * @return 最近的可攻击玩家，没有时返回 null
     */
    @Redirect(method = "findTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getNearestPlayer(Lnet/minecraft/world/entity/ai/targeting/TargetingConditions;Lnet/minecraft/world/entity/LivingEntity;DDD)Lnet/minecraft/world/entity/player/Player;"))
    private Player transformation$findNearestAllowedPlayer(Level level, TargetingConditions conditions, LivingEntity source,
                                                           double x, double y, double z) {
        Mob mob = ((TargetGoalAccessor) (Object) this).transformation$mob();
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : level.players()) {
            if (candidate == source || !conditions.test(source, candidate)) {
                continue;
            }
            if (MorphTraits.shouldIgnoreTarget(mob, candidate)) {
                continue;
            }
            double distance = candidate.distanceToSqr(x, y, z);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }
}
