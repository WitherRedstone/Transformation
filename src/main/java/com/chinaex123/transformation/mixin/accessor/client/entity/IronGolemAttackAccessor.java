package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.world.entity.animal.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 铁傀儡攻击动画字段访问器。
 */
@Mixin(IronGolem.class)
public interface IronGolemAttackAccessor {

    /**
     * 设置攻击动画刻数。
     *
     * @param value 新的攻击动画刻数
     */
    @Accessor("attackAnimationTick")
    void transformation$setAttackAnimationTick(int value);
}
