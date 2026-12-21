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

    /** O 键界面主面板底板贴图，居中铺满整个形变/图鉴窗口背景。 */
    public static final ResourceLocation PANEL = rl("panel.png");

    /** 顶部页签按钮（形变 / 图鉴）未选中且未悬停时的常态贴图。 */
    public static final ResourceLocation TAB_NORMAL = rl("tab_normal.png");
    /** 顶部页签按钮（形变 / 图鉴）未选中且鼠标悬停时的贴图。 */
    public static final ResourceLocation TAB_HOVER = rl("tab_hover.png");
    /** 顶部页签按钮（形变 / 图鉴）处于当前页签时的选中贴图。 */
    public static final ResourceLocation TAB_SELECTED = rl("tab_selected.png");

    /** 左侧分类按钮（生物 / 怪物 / 收藏）未选中且未悬停时的常态贴图。 */
    public static final ResourceLocation SIDE_NORMAL = rl("side_normal.png");
    /** 左侧分类按钮（生物 / 怪物 / 收藏）未选中且鼠标悬停时的贴图。 */
    public static final ResourceLocation SIDE_HOVER = rl("side_hover.png");
    /** 左侧分类按钮（生物 / 怪物 / 收藏）处于当前分类时的选中贴图。 */
    public static final ResourceLocation SIDE_SELECTED = rl("side_selected.png");

    /** 卡片网格中已收录形变卡片的常态贴图，用于非当前形态且鼠标未悬停的卡片。 */
    public static final ResourceLocation CARD_NORMAL = rl("card_normal.png");
    /** 已收录形变卡片在鼠标悬停且不是当前形态时的贴图。 */
    public static final ResourceLocation CARD_HOVER = rl("card_hover.png");
    /** 卡片网格中当前正在使用的形变卡片贴图，带金色选中边框。 */
    public static final ResourceLocation CARD_SELECTED = rl("card_selected.png");

    /** 图鉴中未收录或暂无形变定义的卡片底图，配合遮罩把模型压成剪影。 */
    public static final ResourceLocation CARD_LOCKED = rl("card_locked.png");
    /** 未收录或暂无形变定义的卡片在鼠标悬停时的底图，边框比常态略亮。 */
    public static final ResourceLocation CARD_LOCKED_HOVER = rl("card_locked_hover.png");

    /** 盖在未收录卡片模型上的半透明深色遮罩贴图，用于显示剪影。 */
    public static final ResourceLocation CARD_LOCKED_OVERLAY = rl("card_locked_overlay.png");

    /** 卡片底部生命值行左侧的心形图标贴图。 */
    public static final ResourceLocation ICON_HEART = rl("icon_heart.png");
    /** 已收藏卡片右上角的星标贴图。 */
    public static final ResourceLocation ICON_STAR = rl("icon_star.png");

    /** 界面右上角关闭按钮未悬停时的常态贴图。 */
    public static final ResourceLocation CLOSE_NORMAL = rl("close_normal.png");
    /** 界面右上角关闭按钮在鼠标悬停时的贴图。 */
    public static final ResourceLocation CLOSE_HOVER = rl("close_hover.png");

    /** 卡片网格右侧滚动条的轨道贴图，条目超过三行时出现。 */
    public static final ResourceLocation SCROLL_TRACK = rl("scroll_track.png");
    /** 卡片网格右侧滚动条的滑块贴图，按高度三段拉伸绘制。 */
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
