package com.chinaex123.transformation.api.ability;

import com.mojang.datafixers.util.Either;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * 技能参数集合。
 * <p>
 * 对应 JSON 里 ability.params 的内容，每个参数值在解析时保存为数字或字符串两种形式之一。
 * 技能实现通过 getDouble、getInt 等方法按需读取，
 * 并在参数缺失或格式不对时返回调用方给定的默认值，
 * 同时携带 JSON 里 ability.effects 对应的状态效果列表。
 */
public final class AbilityParams {

    /** 空参数集合，不含任何参数值与状态效果，供没有参数需求的技能直接使用。 */
    public static final AbilityParams EMPTY = new AbilityParams(Map.of(), List.of());

    /** 参数键到参数值的映射，Either 左边为数字、右边为字符串。 */
    private final Map<String, Either<Double, String>> values;

    /** 技能携带的状态效果列表，对应 JSON 里 ability.effects。 */
    private final List<EffectSpec> effects;

    /**
     * 创建不带状态效果的技能参数集合。
     * <p>
     * 状态效果列表使用空列表，参数映射在内部做不可变拷贝。
     *
     * @param values 参数键到参数值的映射
     */
    public AbilityParams(Map<String, Either<Double, String>> values) {
        this(values, List.of());
    }

    /**
     * 创建技能参数集合。
     * <p>
     * 对参数映射与状态效果列表分别做不可变拷贝，
     * 避免后续外部修改影响已创建的参数集合。
     *
     * @param values  参数键到参数值的映射
     * @param effects 技能携带的状态效果列表
     */
    public AbilityParams(Map<String, Either<Double, String>> values, List<EffectSpec> effects) {
        this.values = Map.copyOf(values);
        this.effects = List.copyOf(effects);
    }

    /**
     * 取技能携带的状态效果列表。
     *
     * @return 不可修改的状态效果列表，没有配置时为空列表
     */
    public List<EffectSpec> effects() {
        return this.effects;
    }

    /**
     * 读取一个浮点数参数。
     * <p>
     * 先按参数键取出保存的值，数字形式直接返回，字符串形式尝试按浮点数解析，
     * 参数缺失或解析失败时返回调用方给定的默认值。
     *
     * @param key      参数键
     * @param fallback 参数缺失或无法解析为数字时的默认值
     * @return 参数值或默认值
     */
    public double getDouble(String key, double fallback) {
        Either<Double, String> value = this.values.get(key);
        if (value == null) {
            return fallback;
        }
        if (value.left().isPresent()) {
            return value.left().get();
        }
        try {
            return Double.parseDouble(value.right().orElseThrow());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * 读取一个整数参数。
     * <p>
     * 复用浮点数读取结果并四舍五入，参数缺失或无法解析为数字时返回调用方给定的默认值。
     *
     * @param key      参数键
     * @param fallback 参数缺失或无法解析为数字时的默认值
     * @return 四舍五入后的整数参数值或默认值
     */
    public int getInt(String key, int fallback) {
        return (int) Math.round(this.getDouble(key, fallback));
    }

    /**
     * 读取一个单精度浮点数参数。
     * <p>
     * 复用浮点数读取结果并转为单精度，参数缺失或无法解析为数字时返回调用方给定的默认值。
     *
     * @param key      参数键
     * @param fallback 参数缺失或无法解析为数字时的默认值
     * @return 参数值或默认值
     */
    public float getFloat(String key, float fallback) {
        return (float) this.getDouble(key, fallback);
    }

    /**
     * 读取一个布尔参数。
     * <p>
     * 支持数字形式（0 为假，非 0 为真）与字符串形式（true、false 或可解析为数字的文本），
     * 参数缺失或无法解析时返回调用方给定的默认值。
     *
     * @param key      参数键
     * @param fallback 参数缺失或无法解析时的默认值
     * @return 参数值或默认值
     */
    public boolean getBoolean(String key, boolean fallback) {
        Either<Double, String> value = this.values.get(key);
        if (value == null) {
            return fallback;
        }
        if (value.left().isPresent()) {
            return value.left().get() != 0.0D;
        }
        String text = value.right().orElse("");
        if ("true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text)) {
            return false;
        }
        try {
            return Double.parseDouble(text) != 0.0D;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * 读取一个字符串参数。
     * <p>
     * 字符串形式直接返回，数字形式为整数时按长整型输出、否则按浮点数输出，
     * 参数缺失时返回调用方给定的默认值。
     *
     * @param key      参数键
     * @param fallback 参数缺失时的默认值
     * @return 参数值或默认值
     */
    @Nullable
    public String getString(String key, @Nullable String fallback) {
        Either<Double, String> value = this.values.get(key);
        if (value == null) {
            return fallback;
        }
        if (value.right().isPresent()) {
            return value.right().get();
        }
        double number = value.left().orElse(0.0D);
        return number == Math.rint(number) ? Long.toString((long) number) : Double.toString(number);
    }

    /**
     * 判断是否存在指定参数。
     *
     * @param key 参数键
     * @return 存在返回 true，否则返回 false
     */
    public boolean has(String key) {
        return this.values.containsKey(key);
    }
}
