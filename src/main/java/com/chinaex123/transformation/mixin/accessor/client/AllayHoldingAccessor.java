package com.chinaex123.transformation.mixin.accessor.client;

import net.minecraft.world.entity.animal.allay.Allay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 悦灵手持物品动画字段访问器。
 */
@Mixin(Allay.class)
public interface AllayHoldingAccessor {

    @Accessor("holdingItemAnimationTicks")
    float transformation$getHoldingTicks();

    @Accessor("holdingItemAnimationTicks")
    void transformation$setHoldingTicks(float value);

    @Accessor("holdingItemAnimationTicks0")
    float transformation$getPrevHoldingTicks();

    @Accessor("holdingItemAnimationTicks0")
    void transformation$setPrevHoldingTicks(float value);
}
