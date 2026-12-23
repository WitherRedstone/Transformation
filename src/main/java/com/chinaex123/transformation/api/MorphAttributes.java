package com.chinaex123.transformation.api;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 形变属性工具。
 * <p>
 * 把形变目标属性值转换成作用于玩家的属性修饰符，目标值由生物默认属性与 JSON 里 attributes 的覆盖项合并。
 * 按目标值减玩家基础值注册 ADD_VALUE 修饰符，取消形变时按固定 id 移除，并临时添加飞行能力修饰符。
 */
public final class MorphAttributes {

    /**
     * 一条可配置属性的绑定关系。
     *
     * @param key         JSON 配置里的属性键名
     * @param attribute   对应的原版属性
     * @param playerBase  玩家原版基础值，用来把配置的目标值换算成修饰符增量
     */
    public record Binding(String key, Holder<Attribute> attribute, double playerBase) {
    }

    /** 属性键到绑定关系的映射。 */
    private static final Map<String, Binding> BINDINGS = createBindings();

    /** 形变飞行能力修饰符的固定 id，加在 NeoForge 的 creative_flight 属性上。 */
    private static final ResourceLocation FLIGHT_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(Transformation.MODID, "morph_flight");

    private MorphAttributes() {
    }

    /**
     * 建立属性键到绑定关系的映射。
     * <p>
     * 登记所有允许在 JSON 里配置的属性，并转成不可变映射。
     *
     * @return 不可变的属性绑定表
     */
    private static Map<String, Binding> createBindings() {
        Map<String, Binding> map = new HashMap<>();
        put(map, "max_health", Attributes.MAX_HEALTH, 20.0);
        put(map, "movement_speed", Attributes.MOVEMENT_SPEED, 0.1);
        put(map, "swim_speed", NeoForgeMod.SWIM_SPEED, 1.0);
        put(map, "attack_damage", Attributes.ATTACK_DAMAGE, 1.0);
        put(map, "attack_speed", Attributes.ATTACK_SPEED, 4.0);
        put(map, "attack_knockback", Attributes.ATTACK_KNOCKBACK, 0.0);
        put(map, "armor", Attributes.ARMOR, 0.0);
        put(map, "armor_toughness", Attributes.ARMOR_TOUGHNESS, 0.0);
        put(map, "knockback_resistance", Attributes.KNOCKBACK_RESISTANCE, 0.0);
        put(map, "step_height", Attributes.STEP_HEIGHT, 0.6);
        put(map, "scale", Attributes.SCALE, 1.0);
        put(map, "jump_strength", Attributes.JUMP_STRENGTH, 0.42);
        put(map, "entity_interaction_range", Attributes.ENTITY_INTERACTION_RANGE, 3.0);
        put(map, "block_interaction_range", Attributes.BLOCK_INTERACTION_RANGE, 4.5);
        put(map, "safe_fall_distance", Attributes.SAFE_FALL_DISTANCE, 3.0);
        put(map, "fall_damage_multiplier", Attributes.FALL_DAMAGE_MULTIPLIER, 1.0);
        put(map, "gravity", Attributes.GRAVITY, 0.08);
        put(map, "luck", Attributes.LUCK, 0.0);
        return Map.copyOf(map);
    }

    /**
     * 往绑定表里登记一条属性。
     *
     * @param map        待填充的绑定表
     * @param key        JSON 配置键名
     * @param attribute  对应的原版属性
     * @param playerBase 玩家原版基础值
     */
    private static void put(Map<String, Binding> map, String key, Holder<Attribute> attribute, double playerBase) {
        map.put(key, new Binding(key, attribute, playerBase));
    }

    /**
     * 获取所有支持的属性键，供配置校验与界面提示使用。
     *
     * @return 属性键集合
     */
    public static Set<String> supportedKeys() {
        return BINDINGS.keySet();
    }

    /**
     * 按形变生物类型与数据包覆写值应用属性。
     * <p>
     * 先继承生物默认属性，再叠加 JSON 里 attributes 的覆盖项，生物没有的属性保持玩家原值。
     *
     * @param entity    目标实体，形变时为服务端玩家
     * @param morphType 形变生物类型，可为 null
     * @param overrides JSON 里显式配置的属性目标值
     */
    public static void applyForMorph(LivingEntity entity, @Nullable EntityType<?> morphType, Map<String, Double> overrides) {
        applyForMorph(entity, morphType, null, overrides);
    }

    /**
     * 按形变生物类型、变体与数据包覆写值应用属性。
     * <p>
     * 继承值优先取同类型活体的运行期实际属性，找不到时回退默认属性，再叠加 JSON 覆盖。
     *
     * @param entity    目标实体，形变时为服务端玩家
     * @param morphType 形变生物类型，可为 null
     * @param variant   形变变体 NBT，可为 null
     * @param overrides JSON 里显式配置的属性目标值
     */
    public static void applyForMorph(LivingEntity entity, @Nullable EntityType<?> morphType,
                                     @Nullable CompoundTag variant, Map<String, Double> overrides) {
        Map<String, Double> targets = new HashMap<>();
        if (morphType != null) {
            var samples = MorphAttributeObservations.get(entity.level(), entity.position());
            MorphAttributeObservations.Sample sample = MorphAttributeObservations.find(samples, morphType, variant);
            targets.putAll(inheritedTargets(morphType, sample));
            if (MorphTraits.hasAmphibiousSpeed(morphType)) {
                targets.put("swim_speed", MorphTraits.AMPHIBIOUS_WATER_SPEED_FACTOR);
            } else if (MorphTraits.fastSwimmer(morphType)) {
                targets.put("swim_speed", MorphTraits.FAST_SWIMMER_WATER_SPEED_FACTOR);
            }
        }
        targets.putAll(overrides);
        apply(entity, targets);
        if (MorphTraits.canFly(morphType)) {
            AttributeInstance flight = entity.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
            if (flight != null) {
                flight.addTransientModifier(new AttributeModifier(FLIGHT_MODIFIER_ID, 1.0D, AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }

    /**
     * 把观察样本与 JSON 覆盖值写成预览实体的属性绝对值，供图鉴卡片显示真实形变血量。
     * <p>
     * 预览实体不入世界，直接 setBaseValue，跳过 scale 与 movement_speed。
     *
     * @param preview   客户端预览假实体
     * @param sample    观察样本，可为 null
     * @param overrides JSON 覆盖值
     */
    public static void applyToPreview(LivingEntity preview, @Nullable MorphAttributeObservations.Sample sample,
                                      Map<String, Double> overrides) {
        if (sample != null) {
            for (Binding binding : BINDINGS.values()) {
                if ("scale".equals(binding.key()) || "movement_speed".equals(binding.key())) {
                    continue;
                }
                Double value = sample.attributes().get(binding.attribute());
                if (value != null) {
                    setBaseValue(preview, binding.attribute(), value);
                }
            }
        }
        for (Map.Entry<String, Double> entry : overrides.entrySet()) {
            Binding binding = BINDINGS.get(entry.getKey());
            if (binding != null) {
                setBaseValue(preview, binding.attribute(), entry.getValue());
            }
        }
    }

    /** 写入预览实体属性绝对值，未知或缺失属性跳过。 */
    private static void setBaseValue(LivingEntity entity, Holder<Attribute> attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /**
     * 读取活体运行期实际生命上限，含难度模组注入的修饰。
     * <p>
     * 只观察生命上限，不继承力量、速度、装备等临时增益。
     */
    public static Map<Holder<Attribute>, Double> readObservedAttributes(LivingEntity entity) {
        AttributeInstance instance = entity.getAttribute(Attributes.MAX_HEALTH);
        if (instance == null) {
            return Map.of();
        }
        return Map.of(Attributes.MAX_HEALTH, instance.getValue());
    }

    /**
     * 读取生物类型默认属性里与玩家共通的条目。
     * <p>
     * 优先采用观察样本里的实际值，不继承 scale 与 movement_speed。
     *
     * @param type   生物实体类型
     * @param sample 同类型活体观察样本，可为 null
     * @return 属性键到生物目标值的映射
     */
    public static Map<String, Double> inheritedTargets(EntityType<?> type,
                                                       @Nullable MorphAttributeObservations.Sample sample) {
        Map<String, Double> targets = new HashMap<>();
        if (sample != null) {
            for (Binding binding : BINDINGS.values()) {
                if ("scale".equals(binding.key()) || "movement_speed".equals(binding.key())) {
                    continue;
                }
                Double value = sample.attributes().get(binding.attribute());
                if (value != null) {
                    targets.put(binding.key(), value);
                }
            }
        }
        targets.putAll(defaultTargets(type, targets.keySet()));
        return targets;
    }

    /** 读取生物类型默认属性里与玩家共通的条目，不覆盖已由观察样本提供的值。 */
    @SuppressWarnings("unchecked")
    private static Map<String, Double> defaultTargets(EntityType<?> type, Set<String> alreadyProvided) {
        AttributeSupplier supplier;
        try {
            supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
        } catch (Exception e) {
            return Map.of();
        }
        if (supplier == null) {
            return Map.of();
        }
        Map<String, Double> targets = new HashMap<>();
        for (Binding binding : BINDINGS.values()) {
            if ("scale".equals(binding.key()) || "movement_speed".equals(binding.key())
                    || alreadyProvided.contains(binding.key())) {
                continue;
            }
            if (supplier.hasAttribute(binding.attribute())) {
                targets.put(binding.key(), supplier.getValue(binding.attribute()));
            }
        }
        return targets;
    }

    /**
     * 应用形变属性。
     * <p>
     * 先清掉旧修饰符再按目标值应用，重复调用幂等；未知属性键记日志跳过，当前生命溢出时压回上限。
     *
     * @param entity  目标实体，形变时为服务端玩家
     * @param targets 属性键到目标值的映射，值为形变后的绝对值而非增量
     */
    public static void apply(LivingEntity entity, Map<String, Double> targets) {
        removeModifiers(entity);
        for (Map.Entry<String, Double> entry : targets.entrySet()) {
            Binding binding = BINDINGS.get(entry.getKey());
            if (binding == null) {
                Transformation.LOGGER.warn("Unknown morph attribute '{}' ignored (supported: {})", entry.getKey(), BINDINGS.keySet());
                continue;
            }
            AttributeInstance instance = entity.getAttribute(binding.attribute());
            if (instance == null) {
                continue;
            }
            double amount = entry.getValue() - binding.playerBase();
            if (Math.abs(amount) < 1.0E-6) {
                continue;
            }
            instance.addTransientModifier(new AttributeModifier(modifierId(binding.key()), amount, AttributeModifier.Operation.ADD_VALUE));
        }
        clampHealth(entity);
    }

    /**
     * 移除所有由形变添加的属性修饰符。
     * <p>
     * 按固定 id 逐项移除，可安全重复调用。
     *
     * @param entity 目标实体，取消形变时为服务端玩家
     */
    public static void remove(LivingEntity entity) {
        removeModifiers(entity);
        clampHealth(entity);
    }

    /**
     * 只移除修饰符，不处理当前生命值。
     * <p>
     * 供 apply 在应用新属性前清理旧修饰符，避免切换形态时被中间态压血。
     *
     * @param entity 目标实体
     */
    private static void removeModifiers(LivingEntity entity) {
        for (Binding binding : BINDINGS.values()) {
            AttributeInstance instance = entity.getAttribute(binding.attribute());
            if (instance != null) {
                instance.removeModifier(modifierId(binding.key()));
            }
        }
        AttributeInstance flight = entity.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight != null) {
            flight.removeModifier(FLIGHT_MODIFIER_ID);
        }
    }

    /**
     * 当前生命超出最大生命时压回上限。
     *
     * @param entity 目标实体
     */
    private static void clampHealth(LivingEntity entity) {
        if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    /**
     * 生成属性修饰符的固定 id。
     *
     * @param key 属性键名
     * @return 该属性对应的修饰符 id
     */
    private static ResourceLocation modifierId(String key) {
        return ResourceLocation.fromNamespaceAndPath(Transformation.MODID, "morph_" + key);
    }
}
