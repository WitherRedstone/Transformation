package com.chinaex123.transformation.api;

import com.chinaex123.transformation.init.MODEntityTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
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

    /** 其他模组通过 API 追加的同类免战规则，参数为索敌生物与被索敌玩家。 */
    private static final List<BiPredicate<Mob, Player>> TRUCE_RULES = new CopyOnWriteArrayList<>();

    /** 美西螈形变在陆地上的移动输入缩放系数：玩家原移速属性 0.1 乘该系数得到等效 0.05 的陆地慢爬速度。 */
    public static final double AXOLOTL_LAND_SPEED_FACTOR = 0.5D;

    private MorphTraits() {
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
        return MODEntityTags.has(type, MODEntityTags.CAN_FLY);
    }

    /**
     * 判断该生物类型是否在白天阳光下燃烧。
     *
     * @param type 生物实体类型
     * @return 会燃烧返回 true
     */
    public static boolean burnsInDaylight(EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.BURNS_IN_DAYLIGHT);
    }

    /**
     * 判断该生物类型是否在高温群系持续受伤。
     *
     * @param type 生物实体类型
     * @return 会受高温伤害返回 true
     */
    public static boolean meltsInHotBiome(EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.MELTS_IN_HOT_BIOME);
    }

    /**
     * 判断该生物类型形变后是否获得虚拟夜视。
     * <p>
     * 由 {@code transformation:night_vision} 标签驱动，数据包可直接追加生物。
     *
     * @param type 生物实体类型，可为 null
     * @return 获得夜视返回 true
     */
    public static boolean hasNightVision(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.NIGHT_VISION);
    }

    /**
     * 判断该生物类型形变后是否获得虚拟缓降。
     *
     * @param type 生物实体类型，可为 null
     * @return 获得缓降返回 true
     */
    public static boolean hasSlowFalling(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.SLOW_FALLING);
    }

    /**
     * 判断该生物类型是否需要在详情里显示“拥有被动能力”。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 has_passive 标签返回 true
     */
    public static boolean hasPassiveHint(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HAS_PASSIVE);
    }

    /**
     * 判断该生物类型是否需要在详情里显示“拥有技能”。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 has_ability 标签返回 true
     */
    public static boolean hasAbilityHint(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HAS_ABILITY);
    }

    /**
     * 判断该生物类型是否需要在详情里显示“拥有额外动作”。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 has_extra_action 标签返回 true
     */
    public static boolean hasExtraActionHint(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HAS_EXTRA_ACTION);
    }

    /**
     * 判断玩家当前是否形变为美西螈。
     * <p>
     * 美西螈形变有独立的水陆移速、氧气与干涸规则，服务端逻辑与客户端渲染共用此判定。
     *
     * @param player 玩家实例，可为 null
     * @return 形变为美西螈返回 true
     */
    public static boolean isAxolotl(@Nullable Player player) {
        return player != null && currentType(player) == EntityType.AXOLOTL;
    }

    /**
     * 判断玩家当前是否处于犰狳蜷缩状态。
     * <p>
     * 条件为当前形变是犰狳、玩家正按住潜行且不是旁观者；
     * 蜷缩时服务端按犰狳原版公式减伤，客户端渲染蜷缩模型，同时禁止自主移动。
     *
     * @param player 玩家实例，可为 null
     * @return 处于犰狳蜷缩状态返回 true
     */
    public static boolean isArmadilloCurled(@Nullable Player player) {
        return player != null && player.isShiftKeyDown() && !player.isSpectator()
                && currentType(player) == EntityType.ARMADILLO;
    }

    /**
     * 判断玩家当前是否处于骆驼卧下状态。
     * <p>
     * 条件为当前形变是骆驼、玩家正按住潜行、不在飞行且不是旁观者；
     * 卧下期间按原版骆驼行为不能移动，碰撞箱与眼高换成骆驼坐姿尺寸。
     *
     * @param player 玩家实例，可为 null
     * @return 处于骆驼卧下状态返回 true
     */
    public static boolean isCamelSitting(@Nullable Player player) {
        return player != null && player.isShiftKeyDown() && !player.isSpectator() && !player.getAbilities().flying
                && currentType(player) == EntityType.CAMEL;
    }

    /**
     * 汇总该生物类型形变后实际拥有的被动能力本地化键。
     * <p>
     * 根据真实生效的特性标签与类型自动推导，供界面按住 Shift 时展示被动说明，
     * 顺序固定为夜视、缓降、飞行、火焰免疫、水下呼吸、怕水、日光燃烧、高温融化；
     * 只打了 has_passive 标签但没有具体条目时用通用说明兜底。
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
        if (neverDrowns(type)) {
            keys.add("transformation.passive.never_drowns");
        } else if (canBreatheUnderwater(type) && type != EntityType.AXOLOTL) {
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
        if (keys.isEmpty() && hasPassiveHint(type)) {
            keys.add("transformation.passive.generic");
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
     * 判断该生物类型形变后是否岸上窒息、水中不窒息。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 drowns_on_land 标签返回 true
     */
    public static boolean drownsOnLand(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.DROWNS_ON_LAND);
    }

    /**
     * 判断该生物类型形变后是否水陆都不窒息。
     * <p>
     * 该标签优先级高于 drowns_on_land，命中后完全跳过氧气机制。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 undrownable 标签返回 true
     */
    public static boolean neverDrowns(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.UNDROWNABLE);
    }

    /**
     * 判断玩家当前形变是否开启了水下呼吸联动。
     * <p>
     * 开启后，岸上窒息形变在带有水下呼吸药水效果时陆地也不消耗氧气；
     * 由形变定义 JSON 的 water_breathing_link 字段控制，默认关闭。
     *
     * @param player 玩家实例，可为 null
     * @return 当前形变开启了该联动返回 true
     */
    public static boolean waterBreathingLink(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        try {
            return MorphApi.currentDefinition(player)
                    .map(MorphDefinition::waterBreathingLink)
                    .orElse(false);
        } catch (Exception e) {
            return false;
        }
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
        return MODEntityTags.has(type, MODEntityTags.WATER_SENSITIVE);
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
