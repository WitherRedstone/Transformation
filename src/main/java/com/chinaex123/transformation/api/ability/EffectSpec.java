package com.chinaex123.transformation.api.ability;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Function;

/**
 * 技能携带的状态效果条目。
 * <p>
 * 对应 JSON 里 ability.effects 数组的一项，可以只写效果 id 字符串使用默认时长与等级，
 * 也可以写成对象指定 duration（持续刻数，默认 200）与 amplifier（等级，默认 0）。
 * 通过字符串与对象两种编解码器统一解析，
 * 并在时长与等级均为默认值时输出字符串形式以简化配置。
 *
 * @param effect    状态效果资源 id，例如 minecraft:speed
 * @param duration  持续时长，单位为游戏刻，默认 200
 * @param amplifier 效果等级，从 0 开始，默认 0
 */
public record EffectSpec(ResourceLocation effect, int duration, int amplifier) {

    /**
     * 对象写法的编解码器，effect 必填，其余字段有默认值。
     * <p>
     * duration 限制在 1 至 1_000_000 之间，默认 200；
     * amplifier 限制在 0 至 255 之间，默认 0。
     */
    private static final Codec<EffectSpec> OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("effect").forGetter(EffectSpec::effect),
            Codec.intRange(1, 1_000_000).optionalFieldOf("duration", 200).forGetter(EffectSpec::duration),
            Codec.intRange(0, 255).optionalFieldOf("amplifier", 0).forGetter(EffectSpec::amplifier)
    ).apply(instance, EffectSpec::new));

    /**
     * 对外编解码器，支持效果 id 字符串与对象两种写法。
     * <p>
     * 解析时字符串写法按默认时长 200、默认等级 0 补全，对象写法直接保留，
     * 序列化时仅在时长为 200 且等级为 0 的情况下输出纯字符串形式。
     */
    public static final Codec<EffectSpec> CODEC = Codec.either(ResourceLocation.CODEC, OBJECT_CODEC).xmap(
            either -> either.map(id -> new EffectSpec(id, 200, 0), Function.identity()),
            spec -> spec.duration() == 200 && spec.amplifier() == 0 ? Either.left(spec.effect()) : Either.right(spec)
    );
}
