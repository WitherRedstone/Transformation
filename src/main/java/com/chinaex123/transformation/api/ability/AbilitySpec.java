package com.chinaex123.transformation.api.ability;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * 形变定义中的技能配置。
 * <p>
 * 对应 JSON 里的 ability 字段，支持两种写法：
 * 直接写技能 id 字符串，或写成对象指定技能 id、冷却刻数与参数。
 * 技能 id 为 none 时表示明确关闭技能，此时不再回退到按生物类型登记的默认技能。
 * 通过字符串与对象两种编解码器统一解析，并在序列化时按是否简化选择输出形式。
 *
 * @param id            技能 id，对应 MorphAbilities 里登记的处理器
 * @param cooldownTicks 覆盖技能的默认冷却刻数，为空时使用技能自身的默认值
 * @param params        技能参数，键为参数名、值为数字或字符串
 * @param effects       技能携带的状态效果列表，对应 ability.effects
 * @param description   主动技能说明，可写本地化键或直接文本，对应 ability.description
 */
public record AbilitySpec(
        String id,
        Optional<Integer> cooldownTicks,
        Map<String, Either<Double, String>> params,
        List<EffectSpec> effects,
        Optional<String> description
) {
    /** 技能参数的编解码器，解析 ability.params 时每个参数值可以是数字或字符串。 */
    public static final Codec<Map<String, Either<Double, String>>> PARAMS_CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.either(Codec.DOUBLE, Codec.STRING));

    /** 对象写法对应的编解码器，type 必填，cooldown_ticks 等其余字段均为可选。 */
    private static final Codec<AbilitySpec> OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("type").forGetter(AbilitySpec::id),
            Codec.intRange(0, 1_000_000).optionalFieldOf("cooldown_ticks").forGetter(AbilitySpec::cooldownTicks),
            PARAMS_CODEC.optionalFieldOf("params", Map.of()).forGetter(AbilitySpec::params),
            EffectSpec.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(AbilitySpec::effects),
            Codec.STRING.optionalFieldOf("description").forGetter(AbilitySpec::description)
    ).apply(instance, AbilitySpec::new));

    /**
     * 对外暴露的编解码器，字符串写法与对象写法都可接受。
     * <p>
     * 解析时字符串转为简化配置、对象直接保留，
     * 序列化时按 isSimple 判断输出纯字符串还是完整对象。
     */
    public static final Codec<AbilitySpec> CODEC = Codec.either(Codec.STRING, OBJECT_CODEC).xmap(
            either -> either.map(AbilitySpec::simple, Function.identity()),
            spec -> spec.isSimple() ? Either.left(spec.id()) : Either.right(spec)
    );

    /**
     * 紧凑构造器，规范化构造时的参数与状态效果集合。
     * <p>
     * 分别对参数映射与状态效果列表做不可变拷贝，
     * 避免后续外部修改影响已创建的技能配置。
     */
    public AbilitySpec {
        params = Map.copyOf(params);
        effects = List.copyOf(effects);
    }

    /**
     * 用技能 id 构造只写字符串的简化配置。
     * <p>
     * 冷却刻数、参数、状态效果与说明均留空，便于序列化为纯字符串形式。
     *
     * @param id 技能 id
     * @return 不带冷却覆盖与参数的技能配置
     */
    public static AbilitySpec simple(String id) {
        return new AbilitySpec(id, Optional.empty(), Map.of(), List.of(), Optional.empty());
    }

    /**
     * 判断该配置是否只有技能 id，没有冷却覆盖与参数。
     *
     * @return 冷却刻数、参数、状态效果与说明均为空时返回 true，否则返回 false
     */
    public boolean isSimple() {
        return this.cooldownTicks.isEmpty() && this.params.isEmpty() && this.effects.isEmpty() && this.description.isEmpty();
    }

    /**
     * 判断该配置是否明确关闭技能。
     * <p>
     * 技能 id 为空白或 none（忽略大小写）时视为关闭，
     * 调用方据此不再回退到按生物类型登记的默认技能。
     *
     * @return 技能 id 为空或为 none 时返回 true，否则返回 false
     */
    public boolean isDisabled() {
        return this.id.isBlank() || "none".equalsIgnoreCase(this.id);
    }
}
