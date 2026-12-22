package com.chinaex123.transformation.api;

import com.chinaex123.transformation.init.MODEntityTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    /** 水陆两栖形变在陆地上的移动输入缩放系数：陆地移速减半。 */
    public static final double AMPHIBIOUS_LAND_SPEED_FACTOR = 0.5D;

    /** 水陆两栖形变在水中的游泳速度倍率：默认 swim_speed 1.0 提升 50% 到 1.5。 */
    public static final double AMPHIBIOUS_WATER_SPEED_FACTOR = 1.5D;

    /** 骆驼起身动画时长，与原版 CamelAnimation 的 CAMEL_STANDUP 一致。 */
    public static final int CAMEL_STANDUP_TICKS = 52;

    /** 击杀触发生命恢复的概率：35%。 */
    public static final float KILL_REGEN_CHANCE = 0.35F;

    /** 击杀触发生命恢复的时长：5 秒，按 20 tick/秒换算。 */
    public static final int KILL_REGEN_TICKS = 100;

    /** 蜜蜂攻击命中使目标中毒的概率：30%。 */
    public static final float BEE_POISON_CHANCE = 0.30F;

    /** 蜜蜂攻击施加的中毒时长：30 秒，按 20 tick/秒换算。 */
    public static final int BEE_POISON_TICKS = 600;

    /** 蜜蜂成功施加中毒时自身扣除的血量：半颗心。 */
    public static final float BEE_POISON_SELF_DAMAGE = 1.0F;

    /** 骆驼每游戏刻回复半心的概率分母：1/900。 */
    public static final int CAMEL_REGEN_CHANCE_DENOMINATOR = 900;

    /** 骆驼每次回复的血量：半颗心。 */
    public static final float CAMEL_REGEN_AMOUNT = 1.0F;

    /** 猫科形变步行输入倍率：原速 ×1.25。 */
    public static final double FELINE_WALK_FACTOR = 1.25D;

    /** 猫科形变疾跑输入倍率：原版疾跑已是 ×1.3，这里补到总计 ×1.75。 */
    public static final double FELINE_SPRINT_FACTOR = 1.75D / 1.3D;

    /** 海豚形变水中游泳速度倍率：默认 swim_speed 1.0 提升 50% 到 1.5。 */
    public static final double FAST_SWIMMER_WATER_SPEED_FACTOR = 1.5D;

    /** 驴/马/骡形变步行输入倍率：原速 ×1.2。 */
    public static final double MOUNT_WALK_FACTOR = 1.2D;

    /** 青蛙形变陆地输入倍率：原速 ×0.4，适配原版青蛙慢走动画。 */
    public static final double FROG_LAND_SPEED_FACTOR = 0.4D;

    /** 青蛙形变击杀岩浆怪掉落对应蛙明灯的概率：25%。 */
    public static final float FROGLIGHT_DROP_CHANCE = 0.25F;

    /** 鹦鹉形变吃曲奇获得中毒的时长：45 秒，按 20 tick/秒换算。 */
    public static final int PARROT_COOKIE_POISON_TICKS = 900;

    /** 鹦鹉形变吃曲奇获得中毒的等级：中毒 V（amplifier 4）。 */
    public static final int PARROT_COOKIE_POISON_AMPLIFIER = 4;

    /** 兔子形变跳跃提升等级：跳跃提升 III（amplifier 2）。 */
    public static final int RABBIT_JUMP_AMPLIFIER = 2;

    /** 炽足兽形变在熔岩外的移动输入倍率：原速的 50%。 */
    public static final double STRIDER_LAND_SPEED_FACTOR = 0.5D;

    /** 嗅探兽形变嗅探动画总时长，与原版 Sniffer 嗅探加挖掘节奏一致。 */
    public static final int SNIFF_DIG_TICKS = 100;

    /** 玩家上一 tick 是否处于骆驼卧姿，用于检测松开潜行的上升沿。 */
    private static final Map<Integer, Boolean> CAMEL_WAS_SITTING = new HashMap<>();

    /** 玩家骆驼起身动画剩余刻数，按玩家实体 id 索引。 */
    private static final Map<Integer, Integer> CAMEL_RISE_TICKS = new HashMap<>();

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
     * 判断该生物类型形变后是否拥有水陆两栖速度调整（陆地减速、水中加速）。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 amphibious_speed 标签返回 true
     */
    public static boolean hasAmphibiousSpeed(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.AMPHIBIOUS_SPEED);
    }

    /**
     * 判断该生物类型形变后是否免疫挖掘疲劳。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 mining_fatigue_immune 标签返回 true
     */
    public static boolean miningFatigueImmune(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.MINING_FATIGUE_IMMUNE);
    }

    /**
     * 判断该生物类型形变后是否拥有击杀触发生命恢复的被动。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 kill_regeneration 标签返回 true
     */
    public static boolean killRegeneration(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.KILL_REGENERATION);
    }

    /** 判断该生物类型形变后是否攻击命中附带中毒。 */
    public static boolean poisonOnAttack(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.POISON_ON_ATTACK);
    }

    /** 判断该生物类型形变后是否缓慢自动回血。 */
    public static boolean camelRegeneration(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.CAMEL_REGENERATION);
    }

    /** 判断该生物类型形变后是否拥有猫科三件套被动。 */
    public static boolean isFeline(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.CAT_TRAITS);
    }

    /** 判断该生物类型形变后是否在陆地扑腾乱蹦。 */
    public static boolean flopsOnLand(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FLOPS_ON_LAND);
    }

    /** 判断该生物类型形变后是否水中游速提升。 */
    public static boolean fastSwimmer(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FAST_SWIMMER);
    }

    /** 判断该生物类型形变后是否拥有坐骑类移速加成。 */
    public static boolean hasMountSpeed(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.MOUNT_SPEED);
    }

    /** 判断该生物类型形变后是否免疫甜浆果丛与细雪负面效果。 */
    public static boolean hasFoxTerrain(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FOX_TERRAIN);
    }

    /** 判断该生物类型形变后是否拥有青蛙陆地动作与蛙明灯掉落。 */
    public static boolean hasFrogTraits(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FROG_TRAITS);
    }

    /** 判断该生物类型形变后是否会在唱片机开始播放时跳舞、且吃曲奇会中毒。 */
    public static boolean hasParrotTraits(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.PARROT_TRAITS);
    }

    /** 判断该生物类型形变后是否获得跳跃提升 3。 */
    public static boolean hasRabbitJump(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.RABBIT_JUMP);
    }

    /** 判断该生物类型形变后是否行走留下雪片。 */
    public static boolean hasSnowTrails(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.SNOW_TRAILS);
    }

    /** 判断该生物类型形变后是否离开岩浆会寒颤发紫、熔岩外移速减半。 */
    public static boolean hasStriderTraits(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.STRIDER_TRAITS);
    }

    /** 判断该生物类型形变后是否交易降价 20%。 */
    public static boolean hasVillagerDiscount(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.VILLAGER_DISCOUNT);
    }

    /** 判断该生物类型形变后是否交易涨价 10%。 */
    public static boolean hasWandererMarkup(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.WANDERER_MARKUP);
    }

    /**
     * 按当前形变 id 返回对应变体的蛙明灯。
     *
     * @param morphId 当前形变 id，可为 null
     * @return 温带/温暖/寒冷青蛙对应的蛙明灯，其他形态返回 null
     */
    @Nullable
    public static ItemLike froglightForMorph(@Nullable ResourceLocation morphId) {
        if (morphId == null) {
            return null;
        }
        return switch (morphId.getPath()) {
            case "frog" -> Items.VERDANT_FROGLIGHT;
            case "frog_warm" -> Items.OCHRE_FROGLIGHT;
            case "frog_cold" -> Items.PEARLESCENT_FROGLIGHT;
            default -> null;
        };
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
     * 推进骆驼形变玩家的起身计时器，每 tick 调用一次。
     * <p>
     * 玩家松开潜行时启动 52 tick 起身动画，期间仍按卧姿处理碰撞箱并锁定水平移动，
     * 避免身体还没站起来就能走动。服务端与客户端各自维护一份计时器。
     *
     * @param player 玩家实例
     */
    public static void tickCamelRise(Player player) {
        if (currentType(player) != EntityType.CAMEL) {
            CAMEL_WAS_SITTING.remove(player.getId());
            CAMEL_RISE_TICKS.remove(player.getId());
            return;
        }
        boolean sitting = player.isShiftKeyDown() && !player.isSpectator() && !player.getAbilities().flying;
        Boolean previous = CAMEL_WAS_SITTING.get(player.getId());
        if (previous != null && previous && !sitting) {
            CAMEL_RISE_TICKS.put(player.getId(), CAMEL_STANDUP_TICKS);
        }
        CAMEL_WAS_SITTING.put(player.getId(), sitting);
        int remaining = CAMEL_RISE_TICKS.getOrDefault(player.getId(), 0);
        if (remaining > 0) {
            CAMEL_RISE_TICKS.put(player.getId(), remaining - 1);
        }
    }

    /**
     * 判断骆驼形变玩家是否还在起身动画期间。
     *
     * @param player 玩家实例，可为 null
     * @return 起身动画未结束返回 true
     */
    public static boolean isCamelRising(@Nullable Player player) {
        return player != null && CAMEL_RISE_TICKS.getOrDefault(player.getId(), 0) > 0;
    }

    /**
     * 汇总该生物类型形变后实际拥有的被动能力本地化键。
     * <p>
     * 根据真实生效的特性标签与类型自动推导，供界面按住 Shift 时展示被动说明，
     * 顺序固定为夜视、缓降、水陆速度、挖掘疲劳免疫、击杀恢复、攻击中毒、骆驼回血、猫科三项、海豚游速、坐骑移速、狐狸地形、青蛙陆地动作、飞行、火焰免疫、窒息/水下呼吸、怕水、日光燃烧、高温融化；
     * 岸上窒息标签优先于通用水下呼吸，美西螈的 JSON 说明已覆盖该内容故跳过。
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
        if (hasAmphibiousSpeed(type)) {
            keys.add("transformation.passive.amphibious_land_speed");
            keys.add("transformation.passive.amphibious_water_speed");
        }
        if (miningFatigueImmune(type)) {
            keys.add("transformation.passive.mining_fatigue_immune");
        }
        if (killRegeneration(type)) {
            keys.add("transformation.passive.kill_regeneration");
        }
        if (poisonOnAttack(type)) {
            keys.add("transformation.passive.bee_poison_attack");
        }
        if (camelRegeneration(type)) {
            keys.add("transformation.passive.camel_regeneration");
        }
        if (isFeline(type)) {
            keys.add("transformation.passive.feline_repel");
            keys.add("transformation.passive.feline_see_invisible");
            keys.add("transformation.passive.feline_speed");
        }
        if (fastSwimmer(type)) {
            keys.add("transformation.passive.fast_swimmer");
        }
        if (hasMountSpeed(type)) {
            keys.add("transformation.passive.mount_speed");
        }
        if (hasFoxTerrain(type)) {
            keys.add("transformation.passive.fox_terrain");
        }
        if (hasFrogTraits(type)) {
            keys.add("transformation.passive.frog_land_slow");
            keys.add("transformation.passive.frog_tongue");
        }
        if (hasParrotTraits(type)) {
            keys.add("transformation.passive.parrot_dance");
            keys.add("transformation.passive.parrot_cookie");
        }
        if (hasRabbitJump(type)) {
            keys.add("transformation.passive.rabbit_jump");
        }
        if (hasSnowTrails(type)) {
            keys.add("transformation.passive.snow_trails");
        }
        if (hasStriderTraits(type)) {
            keys.add("transformation.passive.strider_cold");
        }
        if (hasVillagerDiscount(type)) {
            keys.add("transformation.passive.villager_discount");
        }
        if (hasWandererMarkup(type)) {
            keys.add("transformation.passive.wanderer_markup");
        }
        if (canFly(type)) {
            keys.add("transformation.passive.flight");
        }
        if (fireImmune(type)) {
            keys.add("transformation.passive.fire_immune");
        }
        if (neverDrowns(type)) {
            keys.add("transformation.passive.never_drowns");
        } else if (drownsOnLand(type)) {
            // 岸上窒息的水生形变优先显示完整水陆说明，不再重复通用水下呼吸条目；
            // 美西螈已有 JSON 专属说明覆盖同一内容，跳过避免重复
            if (type != EntityType.AXOLOTL) {
                keys.add("transformation.passive.drowns_on_land");
            }
        } else if (canBreatheUnderwater(type)) {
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
        // 只打 has_passive 标签但没有具体说明时不再补通用文案：
        // 非 Shift 的“该生物拥有被动能力”已经表达了同一件事，Shift 再显示一次是废话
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
        if (isFeline(type) && (mob.getType() == EntityType.CREEPER || mob.getType() == EntityType.PHANTOM)) {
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
