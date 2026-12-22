package com.chinaex123.transformation.api;

import com.chinaex123.transformation.api.ability.AbilitySpec;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Function;

/**
 * 单个形变的完整定义，来自数据包 data/<命名空间>/transformation/morph/<名称>.json。
 * <p>
 * entity 为必填的生物类型。可选字段包括：name 显示名字，可写本地化键或直接文本，不写则读取实体本地化名；
 * name_color 名字颜色，格式为 #RRGGBB；category 分类，可选 animal 或 monster，不写则自动归类；
 * xp_levels 消耗的经验等级；xp_points 消耗的经验值；items 消耗的物品列表，每项含 item 与 count；
 * attributes 形变后玩家的属性目标值；ability 技能配置，可写技能 id 字符串或含 type/cooldown_ticks/params 的对象；
 * variant 实体变体数据，对应实体 NBT 片段，用于区分同一实体类型的特殊形态（例如闪电苦力怕的 powered）；
 * passive 被动说明，可写本地化键或直接文本，按住 Shift 悬停卡片时显示（可自动特征之外额外补充）；
 * water_breathing_link 是否让水下呼吸效果同时阻止岸上窒息，默认关闭。
 *
 * @param entity     生物类型的资源 id，必填
 * @param name       自定义显示名字，可写本地化键或直接文本，为空时取实体本地化名
 * @param nameColor  名字颜色，RGB 整数形式
 * @param category   形变分类，为空时按实体类型自动判断
 * @param xpLevels   消耗的经验等级，0 表示不消耗
 * @param xpPoints   消耗的经验值点数，0 表示不消耗
 * @param items      消耗的物品列表
 * @param attributes 形变后玩家的属性目标值，键为属性名、值为绝对值
 * @param ability    技能配置，为空时按生物类型回退到默认技能
 * @param variant    实体变体数据，套在实体 NBT 上；为空表示该实体类型的基础形态
 * @param passive    额外被动说明列表，每项为本地化键或直接文本
 * @param waterBreathingLink 水下呼吸效果是否同时阻止岸上窒息，默认 false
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
        Optional<AbilitySpec> ability,
        Optional<CompoundTag> variant,
        List<String> passive,
        boolean waterBreathingLink
) {
    /** RGB 颜色编解码器，解析 #RRGGBB 字符串并写成大写十六进制。 */
    public static final Codec<Integer> RGB_COLOR = Codec.STRING.comapFlatMap(MorphDefinition::parseColor, MorphDefinition::formatColor);

    /** 被动说明的编解码器，支持单个字符串或字符串数组两种写法。 */
    private static final Codec<List<String>> PASSIVE_CODEC = Codec.either(Codec.STRING, Codec.STRING.listOf()).xmap(
            either -> either.map(List::of, Function.identity()),
            list -> list.size() == 1 ? Either.left(list.getFirst()) : Either.right(list));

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
            AbilitySpec.CODEC.optionalFieldOf("ability").forGetter(MorphDefinition::ability),
            CompoundTag.CODEC.optionalFieldOf("variant").forGetter(MorphDefinition::variant),
            PASSIVE_CODEC.optionalFieldOf("passive", List.of()).forGetter(MorphDefinition::passive),
            Codec.BOOL.optionalFieldOf("water_breathing_link", false).forGetter(MorphDefinition::waterBreathingLink)
    ).apply(instance, MorphDefinition::new));


    /**
     * 紧凑构造器，把列表与映射固定为不可变副本。
     * <p>
     * 防止数据包解析出的集合在后续被外部修改，保证定义的稳定性。
     */
    public MorphDefinition {
        items = List.copyOf(items);
        attributes = Map.copyOf(attributes);
        variant = variant.map(CompoundTag::copy);
        passive = List.copyOf(passive);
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
     * 写了 name 用自定义名，点分格式的本地化键会翻译成当前语言，否则按直接文本显示；
     * 不写则取实体的本地化名，写了 name_color 则统一染色。
     *
     * @param entityType 定义中实体 id 对应的类型，用于取本地化名
     * @return 带颜色的展示名字
     */
    public Component displayName(EntityType<?> entityType) {
        Component base = this.name.<Component>map(raw -> isTranslationKey(raw)
                ? Component.translatable(raw) : Component.literal(raw)).orElseGet(entityType::getDescription);
        if (this.nameColor.isPresent()) {
            return base.copy().withStyle(style -> style.withColor(this.nameColor.get()));
        }
        return base;
    }

    /**
     * 判断名字是不是本地化键。
     * <p>
     * 协议是小写字母、数字、下划线、连字符和点组成的点分路径，至少包含一个点；
     * 不含点的自定义名仍按直接文本处理，保证旧数据包的中文名继续可用。
     *
     * @param raw 数据包里写的名字
     * @return 符合本地化键格式返回 true，否则返回 false
     */
    private static boolean isTranslationKey(String raw) {
        if (raw.isEmpty() || raw.charAt(0) == '.' || raw.charAt(raw.length() - 1) == '.') {
            return false;
        }
        boolean hasDot = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '.') {
                if (hasDot && raw.charAt(i - 1) == '.') {
                    return false;
                }
                hasDot = true;
            } else if (!(Character.isLowerCase(c) || Character.isDigit(c) || c == '_' || c == '-')) {
                return false;
            }
        }
        return hasDot;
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
     * 取实体变体数据的副本，供套用到预览或渲染假实体时使用。
     *
     * @return 变体数据副本，没有配置变体时返回 null
     */
    @Nullable
    public CompoundTag variantTag() {
        return this.variant.map(CompoundTag::copy).orElse(null);
    }

    /**
     * 判断该定义是否配置了实体变体。
     *
     * @return 配置了变体返回 true
     */
    public boolean hasVariant() {
        return this.variant.isPresent();
    }

    /**
     * 判断给定实体的 NBT 是否满足本定义的变体条件。
     * <p>
     * 只比较 variant 里写出的键：基础形态（未配置 variant）恒为 true；
     * 变体要求每个配置键都存在且值一致，数字类型按数值比较（1 与 1b 视为相同），
     * 嵌套复合标签按键递归比较，其余按标签相等判断。
     *
     * @param entityTag 实体保存得到的 NBT
     * @return 满足变体条件返回 true
     */
    public boolean variantMatches(CompoundTag entityTag) {
        return this.variant.map(compoundTag -> compoundContains(entityTag, compoundTag)).orElse(true);
    }

    /**
     * 计算变体条件的键数量，值越大条件越具体，用于同一实体的多个变体间择优。
     *
     * @return 变体顶层键数量，无变体时为 0
     */
    public int variantKeyCount() {
        return this.variant.map(tag -> tag.getAllKeys().size()).orElse(0);
    }

    /**
     * 递归检查实际复合标签是否包含期望复合标签的全部键与值。
     *
     * @param actual   实际标签
     * @param expected 期望标签
     * @return 全部满足返回 true
     */
    private static boolean compoundContains(CompoundTag actual, CompoundTag expected) {
        for (String key : expected.getAllKeys()) {
            if (!tagMatches(expected.get(key), actual.get(key))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 比较单个标签是否与期望值一致。
     *
     * @param expected 期望标签，可为 null
     * @param actual   实际标签，可为 null
     * @return 一致返回 true
     */
    private static boolean tagMatches(@Nullable Tag expected, @Nullable Tag actual) {
        if (expected == null || actual == null) {
            return false;
        }
        if (expected instanceof CompoundTag expectedCompound) {
            return actual instanceof CompoundTag actualCompound && compoundContains(actualCompound, expectedCompound);
        }
        if (expected instanceof NumericTag expectedNumber && actual instanceof NumericTag actualNumber) {
            return Double.compare(expectedNumber.getAsDouble(), actualNumber.getAsDouble()) == 0;
        }
        return expected.equals(actual);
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
