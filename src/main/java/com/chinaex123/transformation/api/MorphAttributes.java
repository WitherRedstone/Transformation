package com.chinaex123.transformation.api;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 形变属性工具。
 * <p>
 * 把 JSON 里 attributes 配置的目标值转换成作用于玩家的属性修饰符。
 * 配置值是形变后该属性的绝对值，例如 max_health 填 10.0 表示形变后最大生命为 10。
 * 实现上按目标值减玩家原版基础值注册 ADD_VALUE 修饰符，取消形变时按固定 id 全部移除。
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

    private static final Map<String, Binding> BINDINGS = createBindings();

    private MorphAttributes() {
    }

    /**
     * 建立属性键到绑定关系的映射。
     * <p>
     * 键为 JSON 配置里允许使用的属性名，值为对应的属性与玩家原版基础值，
     * 建好后转成不可变映射，避免运行期被外部改动。
     *
     * @return 不可变的属性绑定表
     */
    private static Map<String, Binding> createBindings() {
        Map<String, Binding> map = new HashMap<>();
        put(map, "max_health", Attributes.MAX_HEALTH, 20.0);
        put(map, "movement_speed", Attributes.MOVEMENT_SPEED, 0.1);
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
     * 应用形变属性。
     * <p>
     * 先清掉旧的形变属性修饰符，再按定义应用新的属性目标值。
     * 对同一个实体重复调用是幂等的。未知属性键会记日志并跳过，
     * 目标值与玩家基础值相差极小时视为无需修改；
     * 生命上限被改小导致当前生命溢出时，会把当前生命压回新的上限。
     *
     * @param entity  目标实体，形变时为服务端玩家
     * @param targets 属性键到目标值的映射，值为形变后的绝对值而非增量
     */
    public static void apply(LivingEntity entity, Map<String, Double> targets) {
        remove(entity);
        if (targets.isEmpty()) {
            return;
        }
        boolean touchedMaxHealth = false;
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
            if ("max_health".equals(binding.key())) {
                touchedMaxHealth = true;
            }
        }
        if (touchedMaxHealth && entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    /**
     * 移除所有由形变添加的属性修饰符。
     * <p>
     * 按固定 id 逐项移除，未添加过对应修饰符的属性不受影响，可安全重复调用。
     *
     * @param entity 目标实体，取消形变时为服务端玩家
     */
    public static void remove(LivingEntity entity) {
        for (Binding binding : BINDINGS.values()) {
            AttributeInstance instance = entity.getAttribute(binding.attribute());
            if (instance != null) {
                instance.removeModifier(modifierId(binding.key()));
            }
        }
    }

    /**
     * 生成属性修饰符的固定 id。
     * <p>
     * 使用模组命名空间加属性键名，保证同一属性每次新增和移除用的是同一个 id。
     *
     * @param key 属性键名
     * @return 该属性对应的修饰符 id
     */
    private static ResourceLocation modifierId(String key) {
        return ResourceLocation.fromNamespaceAndPath(Transformation.MODID, "morph_" + key);
    }
}
