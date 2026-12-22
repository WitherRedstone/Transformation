package com.chinaex123.transformation.mixin.accessor.client;

import net.minecraft.client.model.BatModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 蝙蝠模型部件访问器。
 */
@Mixin(BatModel.class)
public interface BatModelAccessor {

    @Accessor("head")
    ModelPart transformation$head();

    @Accessor("body")
    ModelPart transformation$body();
}
