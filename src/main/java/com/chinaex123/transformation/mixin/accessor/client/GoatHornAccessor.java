package com.chinaex123.transformation.mixin.accessor.client;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.animal.goat.Goat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 暴露山羊左右角的实体数据键，供形变假实体按剩余数量设置外观。
 */
@Mixin(Goat.class)
public interface GoatHornAccessor {

    @Accessor("DATA_HAS_LEFT_HORN")
    static EntityDataAccessor<Boolean> transformation$leftHornKey() {
        throw new AssertionError();
    }

    @Accessor("DATA_HAS_RIGHT_HORN")
    static EntityDataAccessor<Boolean> transformation$rightHornKey() {
        throw new AssertionError();
    }
}
