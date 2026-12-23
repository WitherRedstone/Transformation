package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.client.model.FoxModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 狐狸模型部件访问器。
 */
@Mixin(FoxModel.class)
public interface FoxModelAccessor {

    /**
     * 获取狐狸模型的尾巴部件。
     *
     * @return 尾巴部件
     */
    @Accessor("tail")
    ModelPart transformation$tail();
}
