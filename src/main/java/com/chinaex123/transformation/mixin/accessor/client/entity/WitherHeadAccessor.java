package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 凋灵头颅旋转字段访问器。
 */
@Mixin(WitherBoss.class)
public interface WitherHeadAccessor {

    /**
     * 获取三个头颅的俯仰角数组。
     *
     * @return 头颅俯仰角数组
     */
    @Accessor("xRotHeads")
    float[] transformation$xRotHeads();

    /**
     * 获取三个头颅的偏航角数组。
     *
     * @return 头颅偏航角数组
     */
    @Accessor("yRotHeads")
    float[] transformation$yRotHeads();
}
