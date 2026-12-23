package com.chinaex123.transformation.api;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import java.util.Locale;

/**
 * 形变分类。
 * <p>
 * 数据包 JSON 里可以写 category 覆盖默认归类，不写时按实体类型自动判断，
 * 命中 Boss 标签归为 Boss，敌对生物归为怪物，其余归为生物。
 */
public enum MorphCategory implements StringRepresentable {
    /** 生物分类，数据包键名为 animal。 */
    ANIMAL("animal", "transformation.category.animal"),
    /** 怪物分类，数据包键名为 monster。 */
    MONSTER("monster", "transformation.category.monster"),
    /** Boss 分类，数据包键名为 boss，用于末影龙、凋零等首领生物。 */
    BOSS("boss", "transformation.category.boss");

    /** 用于数据包序列化与反序列化的编解码器。 */
    public static final Codec<MorphCategory> CODEC = StringRepresentable.fromEnum(MorphCategory::values);

    /** 分类的字符串标识。 */
    private final String id;

    /** 分类显示名对应的翻译键。 */
    private final String translationKey;

    /**
     * 创建一个分类枚举项。
     *
     * @param id            数据包与内部的字符串标识
     * @param translationKey 该分类显示名对应的翻译键
     */
    MorphCategory(String id, String translationKey) {
        this.id = id;
        this.translationKey = translationKey;
    }

    /**
     * 返回该分类的序列化名称。
     * <p>
     * 即数据包 JSON 里 category 字段应填写的字符串。
     *
     * @return 分类的字符串标识
     */
    @Override
    public String getSerializedName() {
        return this.id;
    }

    /**
     * 获取该分类的翻译键，供语言文件配置显示文本。
     *
     * @return 翻译键
     */
    public String translationKey() {
        return this.translationKey;
    }

    /**
     * 获取该分类用于界面展示的本地化名称。
     *
     * @return 已按当前语言环境翻译的组件
     */
    public Component displayName() {
        return Component.translatable(this.translationKey);
    }

    /**
     * 按字符串标识查找分类。
     * <p>
     * 匹配时忽略大小写；传入 null 或未知标识时返回 null，调用方需要判空。
     *
     * @param id 分类标识，可为 null
     * @return 匹配的分类，未匹配到时返回 null
     */
    public static MorphCategory byId(String id) {
        if (id == null) {
            return null;
        }
        String lower = id.toLowerCase(Locale.ROOT);
        for (MorphCategory category : values()) {
            if (category.id.equals(lower)) {
                return category;
            }
        }
        return null;
    }
}
