package com.chinaex123.transformation.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 贴图按钮。
 * <p>
 * 底图完全来自贴图，分普通、悬停、选中三种状态，文字用字体绘制，
 * 并支持在右侧额外显示一个计数后缀。
 * 各 setter 返回 this，可链式配置按钮。
 */
public class TexturedButton extends AbstractWidget {

    /**
     * 按钮按下回调。
     * <p>
     * 同时传入按钮自身与鼠标按键，方便调用方区分左右键。
     */
    @FunctionalInterface
    public interface PressHandler {

        /**
         * 按钮被点击时调用。
         *
         * @param button     被点击的按钮
         * @param mouseButton 鼠标按键，0 为左键、1 为右键
         */
        void onPress(TexturedButton button, int mouseButton);
    }

    /** 常态底图。 */
    private final ResourceLocation normalTexture;

    /** 悬停底图。 */
    private final ResourceLocation hoverTexture;

    /** 选中底图，为 null 时选中态仍用常态或悬停底图。 */
    @Nullable
    private final ResourceLocation selectedTexture;

    /** 按钮上绘制的文字。 */
    private Component label;

    /** 右侧计数后缀，为空时不绘制。 */
    private String suffix = "";

    private boolean selected;

    /** 是否使用悬停底图，关闭后悬停只改变文字颜色。 */
    private boolean useHoverTexture = true;

    /** 常态文字颜色。 */
    private int normalColor = 0xB9C6DC;

    /** 选中态文字颜色。 */
    private int selectedColor = 0xFFE08C;

    /** 计数后缀颜色。 */
    private int suffixColor = 0x7E8BA3;

    /** 点击回调，未设置时点击不做额外处理。 */
    @Nullable
    private PressHandler pressHandler;

    /**
     * 创建一个贴图按钮。
     *
     * @param x               按钮左上角横坐标
     * @param y               按钮左上角纵坐标
     * @param width           按钮宽度
     * @param height          按钮高度
     * @param normalTexture   常态底图
     * @param hoverTexture    悬停底图
     * @param selectedTexture 选中底图，可为 null
     * @param label           按钮文字
     */
    public TexturedButton(int x, int y, int width, int height,
                          ResourceLocation normalTexture, ResourceLocation hoverTexture,
                          @Nullable ResourceLocation selectedTexture, Component label) {
        super(x, y, width, height, label);
        this.normalTexture = normalTexture;
        this.hoverTexture = hoverTexture;
        this.selectedTexture = selectedTexture;
        this.label = label;
    }

    /**
     * 设置点击回调。
     *
     * @param handler 点击时执行的回调
     * @return 当前按钮，便于链式调用
     */
    public TexturedButton onClick(PressHandler handler) {
        this.pressHandler = handler;
        return this;
    }

    /**
     * 设置选中状态。
     *
     * @param selected 是否选中
     * @return 当前按钮，便于链式调用
     */
    public TexturedButton setSelected(boolean selected) {
        this.selected = selected;
        return this;
    }

    /**
     * 获取按钮是否处于选中状态。
     *
     * @return 选中返回 true，否则返回 false
     */
    public boolean isSelected() {
        return this.selected;
    }

    /**
     * 设置右侧计数后缀。
     *
     * @param suffix 后缀文本，null 视为空串
     * @return 当前按钮，便于链式调用
     */
    public TexturedButton setSuffix(String suffix) {
        this.suffix = suffix == null ? "" : suffix;
        return this;
    }

    /**
     * 设置按钮文字。
     *
     * @param label 新文字组件
     * @return 当前按钮，便于链式调用
     */
    public TexturedButton setLabel(Component label) {
        this.label = label;
        return this;
    }

    /**
     * 设置是否使用悬停底图。
     *
     * @param useHoverTexture true 表示悬停切换底图，false 表示只改变文字颜色
     * @return 当前按钮，便于链式调用
     */
    public TexturedButton setUseHoverTexture(boolean useHoverTexture) {
        this.useHoverTexture = useHoverTexture;
        return this;
    }

    /**
     * 设置常态与选中态的文字颜色。
     *
     * @param normalColor   常态文字颜色，ARGB 整数
     * @param selectedColor 选中态文字颜色，ARGB 整数
     * @return 当前按钮，便于链式调用
     */
    public TexturedButton setLabelColors(int normalColor, int selectedColor) {
        this.normalColor = normalColor;
        this.selectedColor = selectedColor;
        return this;
    }

    /**
     * 设置计数后缀的文字颜色。
     *
     * @param suffixColor 后缀颜色，ARGB 整数
     * @return 当前按钮，便于链式调用
     */
    public TexturedButton setSuffixColor(int suffixColor) {
        this.suffixColor = suffixColor;
        return this;
    }

    /**
     * 判断鼠标是否落在按钮有效区域内。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     * @return 按钮可用且鼠标在区域内时返回 true
     */
    private boolean isHoveredAt(int mouseX, int mouseY) {
        return this.active && mouseX >= this.getX() && mouseX < this.getX() + this.width
                && mouseY >= this.getY() && mouseY < this.getY() + this.height;
    }

    /**
     * 绘制按钮本体。
     * <p>
     * 底图按选中、悬停、常态的优先级选取，文字颜色按禁用、选中、悬停、常态选取；
     * 有计数后缀时主文字略向左偏，后缀绘制在按钮右侧。
     *
     * @param graphics    绘图上下文
     * @param mouseX      鼠标横坐标
     * @param mouseY      鼠标纵坐标
     * @param partialTick 帧间时间比例
     */
    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hovered = this.useHoverTexture && this.isHoveredAt(mouseX, mouseY);
        ResourceLocation texture;
        if (this.selected && this.selectedTexture != null) {
            texture = this.selectedTexture;
        } else if (hovered) {
            texture = this.hoverTexture;
        } else {
            texture = this.normalTexture;
        }
        graphics.blit(texture, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);

        Minecraft minecraft = Minecraft.getInstance();
        int textColor;
        if (!this.active) {
            textColor = 0x5C667A;
        } else if (this.selected) {
            textColor = this.selectedColor;
        } else if (hovered) {
            textColor = 0xFFFFFF;
        } else {
            textColor = this.normalColor;
        }

        String text = this.label.getString();
        int textWidth = minecraft.font.width(text);
        int labelCenterX = this.getX() + this.width / 2;
        if (!this.suffix.isEmpty()) {
            labelCenterX = this.getX() + (this.width - 14) / 2;
        }
        int textY = this.getY() + (this.height - 8) / 2;
        RenderSystem.enableBlend();
        graphics.drawCenteredString(minecraft.font, text, labelCenterX, textY, 0xFF000000 | textColor);
        if (!this.suffix.isEmpty()) {
            int suffixWidth = minecraft.font.width(this.suffix);
            int suffixX = this.getX() + this.width - 6 - suffixWidth;
            graphics.drawString(minecraft.font, this.suffix, suffixX, textY, 0xFF000000 | (this.selected ? 0xC9A54E : this.suffixColor), false);
        }
    }

    /**
     * 点击按钮时触发已设置的回调。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     * @param button 鼠标按键，0 为左键、1 为右键
     */
    @Override
    public void onClick(double mouseX, double mouseY, int button) {
        if (this.pressHandler != null) {
            this.pressHandler.onPress(this, button);
        }
    }

    /**
     * 提供按钮的默认旁白文本。
     *
     * @param narrationElementOutput 旁白输出对象
     */
    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        this.defaultButtonNarrationText(narrationElementOutput);
    }
}
