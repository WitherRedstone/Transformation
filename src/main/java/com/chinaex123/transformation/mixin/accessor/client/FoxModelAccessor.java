package com.chinaex123.transformation.mixin.accessor.client;

import net.minecraft.client.model.FoxModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 狐狸模型尾巴部件访问器。
 */
@Mixin(FoxModel.class)
public interface FoxModelAccessor {

    @Accessor("tail")
    ModelPart transformation$tail();
}
