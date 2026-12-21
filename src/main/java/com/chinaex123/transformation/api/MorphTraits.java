package com.chinaex123.transformation.api;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;

/**
 * 形变生物特性工具。
 * <p>
 * 集中提供按实体类型读取生物真实特性与当前形变类型的方法：
 * 体型尺寸、火焰免疫、水下呼吸与怕水判定，供 mixin 与服务端逻辑共用。
 * 全部基于实体类型静态数据，不创建实体实例，客户端与服务端均可安全调用。
 */
public final class MorphTraits {

    /** 白天阳光会燃烧的生物标签，其他模组可用数据包向该标签追加自己的亡灵类生物。 */
    public static final TagKey<EntityType<?>> BURNS_IN_DAYLIGHT = tag("burns_in_daylight");

    /** 接触水会受伤的生物标签，其他模组可用数据包向该标签追加自己的怕水生物。 */
    public static final TagKey<EntityType<?>> WATER_SENSITIVE = tag("water_sensitive");

    /** 在高温群系会持续受伤的生物标签，其他模组可用数据包向该标签追加自己的冰雪类生物。 */
    public static final TagKey<EntityType<?>> MELTS_IN_HOT_BIOME = tag("melts_in_hot_biome");

    /** 形变后可获得飞行能力的生物标签，其他模组可用数据包向该标签追加自己的飞行生物。 */
    public static final TagKey<EntityType<?>> CAN_FLY = tag("can_fly");

    /** 其他模组通过 API 追加的同类免战规则，参数为索敌生物与被索敌玩家。 */
    private static final List<BiPredicate<Mob, Player>> TRUCE_RULES = new CopyOnWriteArrayList<>();

    private MorphTraits() {
    }

    /**
     * 创建本模组命名空间下的实体类型标签键。
     *
     * @param path 标签路径
     * @return 对应的实体类型标签键
     */
    private static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Transformation.MODID, path));
    }

    /**
     * 注册一条自定义同类免战规则。
     * <p>
     * 供其他模组或联动代码扩展：判定某个生物是否应当无视某个形变玩家。
     * 规则只在玩家未处于敌意状态时参与判定，返回 true 表示应当无视该玩家。
     * 内置规则（形变类型与生物类型相同）仍然生效。
     *
     * @param rule 判定规则，参数依次为索敌生物与玩家，返回是否无视
     */
    public static void registerTruceRule(BiPredicate<Mob, Player> rule) {
        if (rule != null) {
            TRUCE_RULES.add(rule);
        }
    }

    /**
     * 判断该生物类型形变后是否拥有被动飞行能力。
     *
     * @param type 生物实体类型，可为 null
     * @return 可飞行返回 true
     */
    public static boolean canFly(@Nullable EntityType<?> type) {
        return type != null && type.is(CAN_FLY);
    }

    /**
     * 判断该生物类型是否在白天阳光下燃烧。
     *
     * @param type 生物实体类型
     * @return 会燃烧返回 true
     */
    public static boolean burnsInDaylight(EntityType<?> type) {
        return type.is(BURNS_IN_DAYLIGHT);
    }

    /**
     * 判断该生物类型是否在高温群系持续受伤。
     *
     * @param type 生物实体类型
     * @return 会受高温伤害返回 true
     */
    public static boolean meltsInHotBiome(EntityType<?> type) {
        return type.is(MELTS_IN_HOT_BIOME);
    }

    /**
     * 判断该生物类型形变后是否获得虚拟夜视。
     *
     * @param type 生物实体类型，可为 null
     * @return 获得夜视返回 true
     */
    public static boolean hasNightVision(@Nullable EntityType<?> type) {
        return type == EntityType.BAT;
    }

    /**
     * 判断该生物类型形变后是否获得虚拟缓降。
     *
     * @param type 生物实体类型，可为 null
     * @return 获得缓降返回 true
     */
    public static boolean hasSlowFalling(@Nullable EntityType<?> type) {
        return type == EntityType.CHICKEN;
    }

    /**
     * 汇总该生物类型形变后实际拥有的被动能力本地化键。
     * <p>
     * 根据真实生效的特性标签与类型自动推导，供界面按住 Shift 时展示被动说明，
     * 顺序固定为夜视、缓降、飞行、火焰免疫、水下呼吸、怕水、日光燃烧、高温融化。
     *
     * @param type 生物实体类型，可为 null
     * @return 被动说明的本地化键列表
     */
    public static List<String> passiveKeys(@Nullable EntityType<?> type) {
        List<String> keys = new java.util.ArrayList<>();
        if (type == null) {
            return keys;
        }
        if (hasNightVision(type)) {
            keys.add("transformation.passive.night_vision");
        }
        if (hasSlowFalling(type)) {
            keys.add("transformation.passive.slow_falling");
        }
        if (canFly(type)) {
            keys.add("transformation.passive.flight");
        }
        if (fireImmune(type)) {
            keys.add("transformation.passive.fire_immune");
        }
        if (canBreatheUnderwater(type)) {
            keys.add("transformation.passive.water_breathing");
        }
        if (isSensitiveToWater(type)) {
            keys.add("transformation.passive.water_sensitive");
        }
        if (burnsInDaylight(type)) {
            keys.add("transformation.passive.burns_in_daylight");
        }
        if (meltsInHotBiome(type)) {
            keys.add("transformation.passive.melts_in_hot_biome");
        }
        return keys;
    }

    /**
     * 取玩家当前形变的实体类型。
     * <p>
     * 玩家未形变、定义在数据包重载后失效或世界尚未就绪时返回 null，
     * 调用方需要自行判空并退回原版行为。
     *
     * @param player 玩家实例，可为 null
     * @return 当前形变对应的实体类型，无有效形变时返回 null
     */
    @Nullable
    public static EntityType<?> currentType(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        try {
            ResourceLocation morphId = MorphApi.currentMorphId(player).orElse(null);
            if (morphId == null) {
                return null;
            }
            Level level = player.level();
            if (level == null) {
                return null;
            }
            MorphDefinition definition = MorphRegistry.get(level, morphId).orElse(null);
            return definition == null ? null : definition.entityType();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 取生物类型的真实体型尺寸。
     * <p>
     * 尺寸描述自带该生物的眼高，返回后可直接作为玩家实体尺寸使用。
     *
     * @param type 生物实体类型
     * @return 该生物的实体尺寸
     */
    public static EntityDimensions dimensions(EntityType<?> type) {
        return type.getDimensions();
    }

    /**
     * 判断该生物类型是否免疫火焰与岩浆伤害。
     *
     * @param type 生物实体类型
     * @return 免疫火焰返回 true
     */
    public static boolean fireImmune(EntityType<?> type) {
        return type.fireImmune();
    }

    /**
     * 判断该生物类型是否可以在水下呼吸。
     *
     * @param type 生物实体类型
     * @return 可以水下呼吸返回 true
     */
    public static boolean canBreatheUnderwater(EntityType<?> type) {
        return type.is(EntityTypeTags.CAN_BREATHE_UNDER_WATER);
    }

    /**
     * 判断该生物类型是否怕水。
     * <p>
     * 烈焰人、末影人、炽足兽、雪傀儡接触水会受到伤害。
     *
     * @param type 生物实体类型
     * @return 怕水返回 true
     */
    public static boolean isSensitiveToWater(EntityType<?> type) {
        return type.is(WATER_SENSITIVE);
    }

    /**
     * 判断生物是否应当无视目标玩家。
     * <p>
     * 玩家形变后的生物类型与这只生物相同时，同类生物不会主动把玩家当作目标；
     * 玩家主动攻击生物后 15 秒内处于敌意状态，同类生物恢复主动攻击。
     *
     * @param mob    准备索敌或正在追击的生物
     * @param player 被索敌的玩家
     * @return 应当无视该玩家返回 true
     */
    public static boolean shouldIgnoreTarget(Mob mob, Player player) {
        EntityType<?> type = currentType(player);
        if (type == null || MorphApi.isHostile(player)) {
            return false;
        }
        if (type == mob.getType()) {
            return true;
        }
        for (BiPredicate<Mob, Player> rule : TRUCE_RULES) {
            if (rule.test(mob, player)) {
                return true;
            }
        }
        return false;
    }
}
