package com.chinaex123.transformation.client.render;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * 界面预览渲染状态。
 * <p>
 * 仅在渲染线程的界面预览期间开启。开启后 LivingEntityRendererMixin 会按体型衰减
 * 模型根节点的上下浮动幅度，例如悦灵自带的悬浮动画。
 * 界面预览会把小体型生物等比放大到预览框大小，模型里以格为单位的固定浮动幅度
 * 放大后会在框里大幅弹跳，所以按身高相对玩家的比例平方衰减，体型越大保留的浮动越多，
 * 小体型只剩轻微浮动。世界里的正常渲染不开启本状态，幅度保持原版。
 */
public final class PreviewRenderState {

    /** 浮动幅度系数，0 表示不处理。 */
    private static float bobFactor = 0.0F;

    private PreviewRenderState() {
    }

    /**
     * 开始一次界面预览渲染，按该生物体型计算浮动衰减系数。
     * <p>
     * 以身高相对 1.8 格玩家的比例平方作为系数，并限制在 0.1 到 1 之间，
     * 保证小体型只留轻微浮动，大体型仍保留接近原版的幅度。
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
     * 应与 begin 成对调用，避免后续正常渲染继续套用衰减。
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
