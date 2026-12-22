package com.chinaex123.transformation.client.gui;

import com.chinaex123.transformation.api.MorphCategory;
import net.minecraft.network.chat.Component;

/**
 * 界面左侧的分类按钮。
 * <p>
 * 收藏分类只在形变页显示，图鉴页切换到收藏时会自动回退到生物分类。
 */
public enum SideTab {

    /** 生物分类，只匹配形变分类为 ANIMAL 的条目。 */
    ANIMAL("transformation.side.animal"),

    /** 怪物分类，只匹配形变分类为 MONSTER 的条目。 */
    MONSTER("transformation.side.monster"),

    /** Boss 分类，只匹配形变分类为 BOSS 的条目。 */
    BOSS("transformation.side.boss"),

    /** 收藏分类，只在形变页可用，由界面单独按收藏标记过滤。 */
    FAVORITES("transformation.side.favorites");

    private final String translationKey;

    /**
     * 创建一个分类枚举项。
     *
     * @param translationKey 分类按钮显示名对应的翻译键
     */
    SideTab(String translationKey) {
        this.translationKey = translationKey;
    }

    /**
     * 获取分类按钮的展示文本。
     *
     * @return 已按当前语言环境翻译的组件
     */
    public Component label() {
        return Component.translatable(this.translationKey);
    }

    /**
     * 判断某个形变分类是否属于当前按钮。
     * <p>
     * 收藏分类不参与此匹配，它的过滤由界面按收藏标记单独处理。
     *
     * @param category 待判断的形变分类
     * @return 当前按钮为生物、怪物或 Boss 且分类相同时返回 true，否则返回 false
     */
    public boolean matches(MorphCategory category) {
        return (this == ANIMAL && category == MorphCategory.ANIMAL)
                || (this == MONSTER && category == MorphCategory.MONSTER)
                || (this == BOSS && category == MorphCategory.BOSS);
    }
}
