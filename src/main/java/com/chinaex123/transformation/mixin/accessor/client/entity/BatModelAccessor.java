package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.client.model.BatModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 蝙蝠模型部件访问器。
 */
@Mixin(BatModel.class)
public interface BatModelAccessor {

    /**
     * 获取蝙蝠模型的头部部件。
     *
     * @return 头部部件
     */
    @Accessor("head")
    ModelPart transformation$head();

    /**
     * 获取蝙蝠模型的身体部件。
     *
     * @return 身体部件
     */
    @Accessor("body")
    ModelPart transformation$body();
}
