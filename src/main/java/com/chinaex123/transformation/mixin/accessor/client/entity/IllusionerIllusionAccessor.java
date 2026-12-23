package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 幻术师分身客户端字段访问器。
 */
@Mixin(Illusioner.class)
public interface IllusionerIllusionAccessor {

    /**
     * 获取客户端分身动画刻数。
     *
     * @return 当前分身动画刻数
     */
    @Accessor("clientSideIllusionTicks")
    int transformation$getClientSideIllusionTicks();

    /**
     * 设置客户端分身动画刻数。
     *
     * @param value 新的动画刻数
     */
    @Accessor("clientSideIllusionTicks")
    void transformation$setClientSideIllusionTicks(int value);

    /**
     * 获取客户端分身偏移数组。
     *
     * @return 分身偏移数组
     */
    @Accessor("clientSideIllusionOffsets")
    Vec3[][] transformation$getClientSideIllusionOffsets();
}
