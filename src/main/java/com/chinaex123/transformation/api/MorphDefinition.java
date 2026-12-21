package com.chinaex123.transformation.api;

import com.chinaex123.transformation.api.ability.AbilitySpec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * 单个形变的完整定义，来自数据包 data/<命名空间>/transformation/morph/<名称>.json。
 * <p>
 * entity 为必填的生物类型。可选字段包括：name 显示名字，不写则读取实体本地化名；
 * name_color 名字颜色，格式为 #RRGGBB；category 分类，可选 animal 或 monster，不写则自动归类；
 * xp_levels 消耗的经验等级；xp_points 消耗的经验值；items 消耗的物品列表，每项含 item 与 count；
 * attributes 形变后玩家的属性目标值；ability 技能配置，可写技能 id 字符串或含 type/cooldown_ticks/params 的对象。
 *
 * @param entity     生物类型的资源 id，必填
 * @param name       自定义显示名字，为空时取实体本地化名
 * @param nameColor  名字颜色，RGB 整数形式
 * @param category   形变分类，为空时按实体类型自动判断
 * @param xpLevels   消耗的经验等级，0 表示不消耗
 * @param xpPoints   消耗的经验值点数，0 表示不消耗
 * @param items      消耗的物品列表
 * @param attributes 形变后玩家的属性目标值，键为属性名、值为绝对值
 * @param ability    技能配置，为空时按生物类型回退到默认技能
 */
public record MorphDefinition(
        ResourceLocation entity,
        Optional<String> name,
        Optional<Integer> nameColor,
        Optional<MorphCategory> category,
        int xpLevels,
        int xpPoints,
        List<MorphCost.ItemCost> items,
        Map<String, Double> attributes,
        Optional<AbilitySpec> ability
) {
    /** RGB 颜色编解码器，解析 #RRGGBB 字符串并写成大写十六进制。 */
    public static final Codec<Integer> RGB_COLOR = Codec.STRING.comapFlatMap(MorphDefinition::parseColor, MorphDefinition::formatColor);

    /** 形变定义的编解码器，各可选字段带缺省值，数量字段有范围限制。 */
    public static final Codec<MorphDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("entity").forGetter(MorphDefinition::entity),
            Codec.STRING.optionalFieldOf("name").forGetter(MorphDefinition::name),
            RGB_COLOR.optionalFieldOf("name_color").forGetter(MorphDefinition::nameColor),
            MorphCategory.CODEC.optionalFieldOf("category").forGetter(MorphDefinition::category),
            Codec.intRange(0, 1_000_000).optionalFieldOf("xp_levels", 0).forGetter(MorphDefinition::xpLevels),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("xp_points", 0).forGetter(MorphDefinition::xpPoints),
            MorphCost.ItemCost.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(MorphDefinition::items),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("attributes", Map.of()).forGetter(MorphDefinition::attributes),
            AbilitySpec.CODEC.optionalFieldOf("ability").forGetter(MorphDefinition::ability)
    ).apply(instance, MorphDefinition::new));

    /**
     * 紧凑构造器，把列表与映射固定为不可变副本。
     * <p>
     * 防止数据包解析出的集合在后续被外部修改，保证定义的稳定性。
     */
    public MorphDefinition {
        items = List.copyOf(items);
        attributes = Map.copyOf(attributes);
    }

    /**
     * 把分离的字段汇总成统一的代价列表。
     * <p>
     * 经验等级与经验值点数分别转成 XpLevels 和 XpPoints，物品列表原样追加。
     * 没有配置任何代价时返回空列表。
     *
     * @return 该形变需要扣除的全部代价
     */
    public List<MorphCost> costs() {
        List<MorphCost> list = new ArrayList<>(this.items.size() + 2);
        if (this.xpLevels > 0) {
            list.add(new MorphCost.XpLevels(this.xpLevels));
        }
        if (this.xpPoints > 0) {
            list.add(new MorphCost.XpPoints(this.xpPoints));
        }
        list.addAll(this.items);
        return list;
    }

    /**
     * 判断该形变是否需要消耗任何代价。
     *
     * @return 经验等级、经验值或物品任意一项有配置时返回 true，否则返回 false
     */
    public boolean hasCost() {
        return this.xpLevels > 0 || this.xpPoints > 0 || !this.items.isEmpty();
    }

    /**
     * 生成形变名字的展示组件。
     * <p>
     * 写了 name 用自定义名，否则取实体的本地化名，写了 name_color 则统一染色。
     *
     * @param entityType 定义中实体 id 对应的类型，用于取本地化名
     * @return 带颜色的展示名字
     */
    public Component displayName(EntityType<?> entityType) {
        Component base = this.name.<Component>map(Component::literal).orElseGet(entityType::getDescription);
        if (this.nameColor.isPresent()) {
            return base.copy().withStyle(style -> style.withColor(this.nameColor.get()));
        }
        return base;
    }

    /**
     * 解析数据包里配置的实体类型。
     *
     * @return 注册表中的实体类型，注册表里查不到时返回 null
     */
    @Nullable
    public EntityType<?> entityType() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(this.entity).orElse(null);
    }

    /**
     * 把代价拼成一行文本，供日志和调试使用。
     * <p>
     * 没有代价时返回 free，否则按代价顺序用逗号连接各条描述。
     *
     * @return 代价的文本描述
     */
    public String describeCosts() {
        if (!this.hasCost()) {
            return "free";
        }
        StringJoiner joiner = new StringJoiner(", ");
        for (MorphCost cost : this.costs()) {
            joiner.add(cost.describe().getString());
        }
        return joiner.toString();
    }

    /**
     * 解析 #RRGGBB 形式的颜色字符串。
     *
     * @param raw 配置里的颜色字符串，可带或不带 # 前缀
     * @return 对应的 RGB 整数，长度或内容非法时返回带原因的错误结果
     */
    private static DataResult<Integer> parseColor(String raw) {
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        if (hex.length() != 6) {
            return DataResult.error(() -> "name_color must be a hex color like \"#55FF55\", got: " + raw);
        }
        try {
            return DataResult.success(Integer.parseInt(hex, 16) & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "Invalid name_color: " + raw);
        }
    }

    /**
     * 把颜色整数格式化为大写十六进制字符串。
     *
     * @param color RGB 颜色整数
     * @return #RRGGBB 形式的字符串
     */
    private static String formatColor(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }
}
