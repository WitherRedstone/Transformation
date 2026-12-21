package com.chinaex123.transformation.client.render;

/**
 * 幽灵渲染状态。
 * <p>
 * 渲染半透明飘魂期间置为激活，RenderTypeMixin 会把不透明实体渲染类型切换为半透明版本，
 * 再配合着色器颜色调低整体透明度。平时保持未激活，不影响正常渲染。
 */
public final class GhostRenderState {

    /** 当前透明度，1.0 表示正常不透明，由 begin / end 成对修改。 */
    private static float alpha = 1.0F;

    private GhostRenderState() {
    }

    /**
     * 进入幽灵渲染状态。
     *
     * @param newAlpha 本次渲染使用的透明度，小于 1 即视为激活
     */
    public static void begin(float newAlpha) {
        alpha = newAlpha;
    }

    /**
     * 退出幽灵渲染状态，恢复完全不透明。
     * <p>
     * 应与 begin 成对调用，避免后续渲染继续套用半透明。
     */
    public static void end() {
        alpha = 1.0F;
    }

    /**
     * 获取当前的渲染透明度。
     *
     * @return 透明度，1.0 为正常不透明
     */
    public static float alpha() {
        return alpha;
    }

    /**
     * 判断当前是否处于幽灵渲染状态。
     *
     * @return 透明度低于 0.999 时返回 true，否则返回 false
     */
    public static boolean active() {
        return alpha < 0.999F;
    }
}
