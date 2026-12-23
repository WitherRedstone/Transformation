package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.world.entity.animal.allay.Allay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 悦灵手持物品动画字段访问器。
 */
@Mixin(Allay.class)
public interface AllayHoldingAccessor {

    /**
     * 获取手持物品动画刻数。
     *
     * @return 当前手持物品动画刻数
     */
    @Accessor("holdingItemAnimationTicks")
    float transformation$getHoldingTicks();

    /**
     * 设置手持物品动画刻数。
     *
     * @param value 新的动画刻数
     */
    @Accessor("holdingItemAnimationTicks")
    void transformation$setHoldingTicks(float value);

    /**
     * 获取上一帧的手持物品动画刻数。
     *
     * @return 上一帧的手持物品动画刻数
     */
    @Accessor("holdingItemAnimationTicks0")
    float transformation$getPrevHoldingTicks();

    /**
     * 设置上一帧的手持物品动画刻数。
     *
     * @param value 新的上一帧动画刻数
     */
    @Accessor("holdingItemAnimationTicks0")
    void transformation$setPrevHoldingTicks(float value);
}
