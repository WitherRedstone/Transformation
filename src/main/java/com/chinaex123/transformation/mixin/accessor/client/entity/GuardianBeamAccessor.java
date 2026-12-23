package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Guardian;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 守卫者激光攻击字段访问器。
 */
@Mixin(Guardian.class)
public interface GuardianBeamAccessor {

    /**
     * 获取攻击目标的实体数据键。
     *
     * @return 攻击目标实体数据键
     */
    @Accessor("DATA_ID_ATTACK_TARGET")
    static EntityDataAccessor<Integer> transformation$attackTargetKey() {
        throw new AssertionError();
    }

    /**
     * 设置客户端激光攻击计时。
     *
     * @param value 新的攻击计时
     */
    @Accessor("clientSideAttackTime")
    void transformation$setClientSideAttackTime(int value);

    /**
     * 设置客户端缓存的攻击目标。
     *
     * @param value 攻击目标
     */
    @Accessor("clientSideCachedAttackTarget")
    void transformation$setClientSideCachedAttackTarget(net.minecraft.world.entity.LivingEntity value);
}
