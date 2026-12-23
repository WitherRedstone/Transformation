package com.chinaex123.transformation.client.render;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * 界面预览渲染状态。
 * <p>
 * 开启后 LivingEntityRendererMixin 按体型衰减模型根节点的上下浮动幅度，
 * 避免小体型生物放大后在预览框里大幅弹跳；世界正常渲染不开启。
 */
public final class PreviewRenderState {

    /** 浮动幅度系数，0 表示不处理。 */
    private static float bobFactor = 0.0F;

    private PreviewRenderState() {
    }

    /**
     * 开始一次界面预览渲染，按该生物体型计算浮动衰减系数。
     * <p>
     * 以身高相对 1.8 格玩家的比例平方作为系数，限制在 0.1 到 1 之间。
     *
     * @param entity 正在预览的生物实体
     */
    public static void begin(LivingEntity entity) {
        float relative = Math.max(entity.getBbHeight(), 0.1F) / 1.8F;
        bobFactor = Mth.clamp(relative * relative, 0.10F, 1.0F);
    }

    /**
     * 结束预览渲染，恢复原版动画。
     * <p>
     * 应与 begin 成对调用。
     */
    public static void end() {
        bobFactor = 0.0F;
    }

    /**
     * 获取当前的浮动幅度系数。
     *
     * @return 浮动幅度系数，0 表示不处理，1 表示保持原版幅度
     */
    public static float bobFactor() {
        return bobFactor;
    }
}
