package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.animal.goat.Goat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 山羊模型部件访问器。
 */
@Mixin(Goat.class)
public interface GoatHornAccessor {

    /**
     * 获取左角的实体数据键。
     *
     * @return 左角实体数据键
     */
    @Accessor("DATA_HAS_LEFT_HORN")
    static EntityDataAccessor<Boolean> transformation$leftHornKey() {
        throw new AssertionError();
    }

    /**
     * 获取右角的实体数据键。
     *
     * @return 右角实体数据键
     */
    @Accessor("DATA_HAS_RIGHT_HORN")
    static EntityDataAccessor<Boolean> transformation$rightHornKey() {
        throw new AssertionError();
    }
}
