package com.chinaex123.transformation.client.gui;

import net.minecraft.network.chat.Component;

/**
 * 界面顶部的两个主页签。
 * <p>
 * 形变页只列出已收录的形变，图鉴页列出游戏内所有生物，
 * 切换页签会重置滚动位置并重建卡片列表。
 */
public enum MorphTab {

    /** 形变页，只显示已收录的形变，可直接切换形态。 */
    MORPH("transformation.tab.morph"),

    /** 图鉴页，显示游戏内所有生物，未收录的显示为剪影；创造模式可直接形变。 */
    BESTIARY("transformation.tab.bestiary");

    private final String translationKey;

    /**
     * 创建一个页签枚举项。
     *
     * @param translationKey 页签显示名对应的翻译键
     */
    MorphTab(String translationKey) {
        this.translationKey = translationKey;
    }

    /**
     * 获取页签的展示文本。
     *
     * @return 已按当前语言环境翻译的组件
     */
    public Component label() {
        return Component.translatable(this.translationKey);
    }
}
