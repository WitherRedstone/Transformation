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
 * 通过遍历附近玩家选出最近的一只猫科形变玩家，
 * 寻路生物走导航、飞行生物走 MoveControl，不修改实体同步状态。
 */
public final class AvoidFelinePlayerGoal extends Goal {
    /** 避让后目标点的距离，足够让生物离开玩家警戒范围。 */
    private static final double FLEE_DISTANCE = 8.0D;

    /** 执行避让的生物。 */
    private final Mob mob;

    /** 感知猫科形变玩家的最大距离。 */
    private final float range;

    /** 逃跑速度倍率。 */
    private final double speed;

    /** 当前最近的猫科形变玩家，没有目标时为 null。 */
    private Player target;

    /**
     * 创建避让目标。
     * <p>
     * 只声明 MOVE 标志，避免与生物其他目标争抢移动控制之外的行为。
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

    /**
     * 判断附近是否存在需要躲开的猫科形变玩家。
     * <p>
     * 先清空上次目标，再遍历世界中的玩家，跳过旁观与创造模式，
     * 选出距离最近且形变类型命中猫科标签的玩家；没有符合条件的目标时返回 false。
     *
     * @return 找到需要避让的猫科形变玩家返回 true，否则返回 false
     */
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

    /**
     * 每 tick 朝远离目标玩家的方向设置逃跑目标点。
     * <p>
     * 先取水平反向向量，两者重合时回退到 x 轴正方向，再按 FLEE_DISTANCE 确定目标点；
     * 寻路生物走导航移动，其余生物（如幻翼）走 MoveControl 并略微抬高目标高度。
     */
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

    /**
     * 停止避让并清理目标。
     * <p>
     * 先清空目标玩家，若为寻路生物则一并停止当前导航。
     */
    @Override
    public void stop() {
        this.target = null;
        if (this.mob instanceof PathfinderMob pathfinder) {
            pathfinder.getNavigation().stop();
        }
    }
}
