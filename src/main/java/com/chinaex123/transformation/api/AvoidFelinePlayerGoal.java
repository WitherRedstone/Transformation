package com.chinaex123.transformation.api;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * 让苦力怕与幻翼躲开猫科形变玩家。
 * <p>
 * 原版苦力怕怕猫、幻翼也怕猫，但玩家形变后仍是 Player 类型，触发不了原版基于 Cat 实体的避让。
 * 这里在目标生物身上加一条避让目标，只在附近有猫科形变玩家时激活；
 * 寻路生物走导航，飞行生物走 MoveControl，不修改实体同步状态。
 */
public final class AvoidFelinePlayerGoal extends Goal {

    /** 避让后目标点的距离，足够让生物离开玩家警戒范围。 */
    private static final double FLEE_DISTANCE = 8.0D;

    private final Mob mob;
    private final float range;
    private final double speed;
    private Player target;

    /**
     * 创建避让目标。
     *
     * @param mob   被驱赶的生物
     * @param range 感知猫科形变玩家的最大距离
     * @param speed 逃跑速度倍率
     */
    public AvoidFelinePlayerGoal(Mob mob, float range, double speed) {
        this.mob = mob;
        this.range = range;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        this.target = null;
        double best = this.range * this.range;
        for (Player player : this.mob.level().players()) {
            if (player.isSpectator() || player.isCreative()) {
                continue;
            }
            EntityType<?> type = MorphTraits.currentType(player);
            if (!MorphTraits.isFeline(type)) {
                continue;
            }
            double distance = player.distanceToSqr(this.mob);
            if (distance < best) {
                best = distance;
                this.target = player;
            }
        }
        return this.target != null;
    }

    @Override
    public void tick() {
        if (this.target == null) {
            return;
        }
        Vec3 away = this.mob.position().subtract(this.target.position());
        away = new Vec3(away.x, 0.0D, away.z);
        if (away.lengthSqr() < 1.0E-4D) {
            away = new Vec3(1.0D, 0.0D, 0.0D);
        }
        away = away.normalize().scale(FLEE_DISTANCE);
        double x = this.mob.getX() + away.x;
        double z = this.mob.getZ() + away.z;
        if (this.mob instanceof PathfinderMob pathfinder) {
            pathfinder.getNavigation().moveTo(x, this.mob.getY(), z, this.speed);
        } else {
            this.mob.getMoveControl().setWantedPosition(x, this.mob.getY() + 1.0D, z, this.speed);
        }
    }

    @Override
    public void stop() {
        this.target = null;
        if (this.mob instanceof PathfinderMob pathfinder) {
            pathfinder.getNavigation().stop();
        }
    }
}
