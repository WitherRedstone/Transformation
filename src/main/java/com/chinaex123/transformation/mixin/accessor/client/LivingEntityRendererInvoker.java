package com.chinaex123.transformation.mixin.accessor.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 生物渲染器渲染层方法访问器。
 */
@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker {

    /**
     * 调用渲染器的 getRenderType 取对应渲染层。
     *
     * @param entity      生物实体
     * @param bodyVisible 本体是否可见
     * @param translucent 是否半透明
     * @param glowing     是否发光描边
     * @return 该实体使用的渲染层
     */
    @Invoker("getRenderType")
    RenderType transformation$invokeGetRenderType(LivingEntity entity, boolean bodyVisible, boolean translucent, boolean glowing);
}
