package com.chinaex123.transformation.client.gui;

import com.chinaex123.transformation.Transformation;
import net.minecraft.resources.ResourceLocation;

/**
 * 界面贴图与布局尺寸常量。
 * <p>
 * 所有界面元素均由这里的贴图绘制，尺寸常量与贴图像素对应。
 */
public final class GuiTextures {

    /** 贴图根目录前缀，拼接在模组命名空间之后。 */
    private static final String ROOT = "textures/gui/";

    /** O 键界面主面板底板贴图。 */
    public static final ResourceLocation PANEL = rl("panel.png");

    /** 顶部页签常态贴图。 */
    public static final ResourceLocation TAB_NORMAL = rl("tab_normal.png");
    /** 顶部页签悬停贴图。 */
    public static final ResourceLocation TAB_HOVER = rl("tab_hover.png");
    /** 顶部页签选中贴图。 */
    public static final ResourceLocation TAB_SELECTED = rl("tab_selected.png");

    /** 左侧分类按钮常态贴图。 */
    public static final ResourceLocation SIDE_NORMAL = rl("side_normal.png");
    /** 左侧分类按钮悬停贴图。 */
    public static final ResourceLocation SIDE_HOVER = rl("side_hover.png");
    /** 左侧分类按钮选中贴图。 */
    public static final ResourceLocation SIDE_SELECTED = rl("side_selected.png");

    /** 已收录形变卡片常态贴图。 */
    public static final ResourceLocation CARD_NORMAL = rl("card_normal.png");
    /** 已收录形变卡片悬停贴图。 */
    public static final ResourceLocation CARD_HOVER = rl("card_hover.png");
    /** 当前形变卡片选中贴图。 */
    public static final ResourceLocation CARD_SELECTED = rl("card_selected.png");

    /** 未收录卡片底图，配合遮罩显示剪影。 */
    public static final ResourceLocation CARD_LOCKED = rl("card_locked.png");
    /** 未收录卡片悬停底图。 */
    public static final ResourceLocation CARD_LOCKED_HOVER = rl("card_locked_hover.png");

    /** 未收录卡片剪影遮罩贴图。 */
    public static final ResourceLocation CARD_LOCKED_OVERLAY = rl("card_locked_overlay.png");

    /** 生命值行心形图标贴图。 */
    public static final ResourceLocation ICON_HEART = rl("icon_heart.png");
    /** 已收藏卡片星标贴图。 */
    public static final ResourceLocation ICON_STAR = rl("icon_star.png");

    /** 关闭按钮常态贴图。 */
    public static final ResourceLocation CLOSE_NORMAL = rl("close_normal.png");
    /** 关闭按钮悬停贴图。 */
    public static final ResourceLocation CLOSE_HOVER = rl("close_hover.png");

    /** 滚动条轨道贴图。 */
    public static final ResourceLocation SCROLL_TRACK = rl("scroll_track.png");
    /** 滚动条滑块贴图。 */
    public static final ResourceLocation SCROLL_THUMB = rl("scroll_thumb.png");

    /** 主面板宽度，单位像素。 */
    public static final int PANEL_W = 324;
    /** 主面板高度，单位像素。 */
    public static final int PANEL_H = 204;

    /** 顶部页签宽度，单位像素。 */
    public static final int TAB_W = 72;
    /** 顶部页签高度，单位像素。 */
    public static final int TAB_H = 20;

    /** 左侧分类按钮宽度，单位像素。 */
    public static final int SIDE_W = 76;
    /** 左侧分类按钮高度，单位像素。 */
    public static final int SIDE_H = 20;

    /** 形变卡片宽度，单位像素。 */
    public static final int CARD_W = 40;
    /** 形变卡片高度，单位像素。 */
    public static final int CARD_H = 50;

    /** 卡片之间的间距，单位像素。 */
    public static final int CARD_GAP = 4;

    /** 心形图标边长，单位像素。 */
    public static final int ICON_HEART_SIZE = 9;
    /** 星形图标边长，单位像素。 */
    public static final int ICON_STAR_SIZE = 9;

    /** 关闭按钮边长，单位像素。 */
    public static final int CLOSE_SIZE = 12;

    /** 滚动条轨道宽度，单位像素。 */
    public static final int SCROLL_TRACK_W = 4;
    /** 滚动条轨道高度，单位像素。 */
    public static final int SCROLL_TRACK_H = 158;
    /** 滚动条滑块高度，单位像素。 */
    public static final int SCROLL_THUMB_H = 24;

    /** 禁止实例化。 */
    private GuiTextures() {
    }

    /**
     * 生成模组命名空间下的贴图路径。
     * <p>
     * gui.blit 需要含 textures/gui/ 前缀的完整路径。
     *
     * @param name 贴图文件名，如 panel.png
     * @return 命名空间下的完整贴图资源位置
     */
    private static ResourceLocation rl(String name) {
        return ResourceLocation.fromNamespaceAndPath(Transformation.MODID, ROOT + name);
    }
}
