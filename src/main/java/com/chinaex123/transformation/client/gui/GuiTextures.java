package com.chinaex123.transformation.client.gui;

import com.chinaex123.transformation.Transformation;
import net.minecraft.resources.ResourceLocation;

/**
 * 界面贴图与布局尺寸常量。
 * <p>
 * 所有界面元素都通过这里的贴图绘制，不在代码里硬画矩形。
 * 贴图统一放在 assets/<命名空间>/textures/gui/ 下，尺寸常量与贴图像素一一对应。
 */
public final class GuiTextures {

    /** 贴图根目录前缀，拼接在模组命名空间之后。 */
    private static final String ROOT = "textures/gui/";

    /** 图鉴主面板背景贴图。 */
    public static final ResourceLocation PANEL = rl("panel.png");

    /** 顶部分类标签的常态贴图。 */
    public static final ResourceLocation TAB_NORMAL = rl("tab_normal.png");
    /** 顶部分类标签的悬停贴图。 */
    public static final ResourceLocation TAB_HOVER = rl("tab_hover.png");
    /** 顶部分类标签的选中贴图。 */
    public static final ResourceLocation TAB_SELECTED = rl("tab_selected.png");

    /** 左侧分组按钮的常态贴图。 */
    public static final ResourceLocation SIDE_NORMAL = rl("side_normal.png");
    /** 左侧分组按钮的悬停贴图。 */
    public static final ResourceLocation SIDE_HOVER = rl("side_hover.png");
    /** 左侧分组按钮的选中贴图。 */
    public static final ResourceLocation SIDE_SELECTED = rl("side_selected.png");

    /** 形变卡片的常态贴图。 */
    public static final ResourceLocation CARD_NORMAL = rl("card_normal.png");
    /** 形变卡片的悬停贴图。 */
    public static final ResourceLocation CARD_HOVER = rl("card_hover.png");
    /** 形变卡片的选中贴图。 */
    public static final ResourceLocation CARD_SELECTED = rl("card_selected.png");

    /** 未收录形变卡片的贴图。 */
    public static final ResourceLocation CARD_LOCKED = rl("card_locked.png");

    /** 覆盖在已收录卡片上的未解锁标记贴图。 */
    public static final ResourceLocation CARD_LOCKED_OVERLAY = rl("card_locked_overlay.png");

    /** 心形图标贴图，用于显示消耗经验等级。 */
    public static final ResourceLocation ICON_HEART = rl("icon_heart.png");
    /** 星形图标贴图，用于显示收藏状态。 */
    public static final ResourceLocation ICON_STAR = rl("icon_star.png");

    /** 关闭按钮的常态贴图。 */
    public static final ResourceLocation CLOSE_NORMAL = rl("close_normal.png");
    /** 关闭按钮的悬停贴图。 */
    public static final ResourceLocation CLOSE_HOVER = rl("close_hover.png");

    /** 滚动条轨道贴图。 */
    public static final ResourceLocation SCROLL_TRACK = rl("scroll_track.png");
    /** 滚动条滑块贴图。 */
    public static final ResourceLocation SCROLL_THUMB = rl("scroll_thumb.png");

    /** 主面板宽度，单位像素。 */
    public static final int PANEL_W = 320;
    /** 主面板高度，单位像素。 */
    public static final int PANEL_H = 200;

    /** 顶部分类标签宽度，单位像素。 */
    public static final int TAB_W = 72;
    /** 顶部分类标签高度，单位像素。 */
    public static final int TAB_H = 20;

    /** 左侧分组按钮宽度，单位像素。 */
    public static final int SIDE_W = 76;
    /** 左侧分组按钮高度，单位像素。 */
    public static final int SIDE_H = 20;

    /** 形变卡片宽度，单位像素。 */
    public static final int CARD_W = 40;
    /** 形变卡片高度，单位像素。 */
    public static final int CARD_H = 50;

    /** 卡片之间的间距，单位像素。 */
    public static final int CARD_GAP = 4;

    /** 心形图标的边长，单位像素。 */
    public static final int ICON_HEART_SIZE = 9;
    /** 星形图标的边长，单位像素。 */
    public static final int ICON_STAR_SIZE = 9;

    /** 关闭按钮的边长，单位像素。 */
    public static final int CLOSE_SIZE = 12;

    /** 滚动条轨道宽度，单位像素。 */
    public static final int SCROLL_TRACK_W = 4;
    /** 滚动条轨道高度，单位像素。 */
    public static final int SCROLL_TRACK_H = 158;
    /** 滚动条滑块高度，单位像素。 */
    public static final int SCROLL_THUMB_H = 24;

    private GuiTextures() {
    }

    /**
     * 生成模组命名空间下的完整贴图路径。
     * <p>
     * gui.blit 需要完整贴图路径，包含 textures/gui/ 前缀，只写文件名会加载失败。
     *
     * @param name 贴图文件名，如 panel.png
     * @return 命名空间下的完整贴图资源位置
     */
    private static ResourceLocation rl(String name) {
        return ResourceLocation.fromNamespaceAndPath(Transformation.MODID, ROOT + name);
    }
}
