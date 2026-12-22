package com.chinaex123.transformation.mixin.accessor.client;

import net.minecraft.world.entity.animal.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 铁傀儡攻击动画计时器访问器。
 */
@Mixin(IronGolem.class)
public interface IronGolemAttackAccessor {

    @Accessor("attackAnimationTick")
    void transformation$setAttackAnimationTick(int value);
}
