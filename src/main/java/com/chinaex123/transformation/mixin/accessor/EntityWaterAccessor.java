package com.chinaex123.transformation.mixin.accessor;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 实体触水状态访问器。
 */
@Mixin(Entity.class)
public interface EntityWaterAccessor {

    /**
     * 设置实体当前是否接触水。
     *
     * @param touchingWater 是否接触水
     */
    @Accessor("wasTouchingWater")
    void transformation$setWasTouchingWater(boolean touchingWater);
}
