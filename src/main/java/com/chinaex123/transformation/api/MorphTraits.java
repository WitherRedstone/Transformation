package com.chinaex123.transformation.api;

import com.chinaex123.transformation.init.MODEntityTags;
import net.minecraft.core.BlockPos;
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
 */
public final class MorphTraits {

    /** 自定义同类免战规则列表。 */
    private static final List<BiPredicate<Mob, Player>> TRUCE_RULES = new CopyOnWriteArrayList<>();

    /** 美西螈陆地移速倍率。 */
    public static final double AXOLOTL_LAND_SPEED_FACTOR = 0.5D;

    /** 两栖形变陆地移速倍率。 */
    public static final double AMPHIBIOUS_LAND_SPEED_FACTOR = 0.5D;

    /** 两栖形变水中移速倍率。 */
    public static final double AMPHIBIOUS_WATER_SPEED_FACTOR = 1.5D;

    /** 骆驼起身动画刻数。 */
    public static final int CAMEL_STANDUP_TICKS = 52;

    /** 击杀触发生命恢复概率。 */
    public static final float KILL_REGEN_CHANCE = 0.35F;

    /** 击杀恢复持续刻数。 */
    public static final int KILL_REGEN_TICKS = 100;

    /** 蜜蜂攻击附带中毒概率。 */
    public static final float BEE_POISON_CHANCE = 0.30F;

    /** 蜜蜂中毒持续刻数。 */
    public static final int BEE_POISON_TICKS = 600;

    /** 洞穴蜘蛛中毒持续刻数。 */
    public static final int CAVE_SPIDER_POISON_TICKS = 600;

    /** 远古守卫者光束持续刻数。 */
    public static final int ELDER_BEAM_TICKS = 100;

    /** 远古守卫者光束单次伤害。 */
    public static final float ELDER_BEAM_DAMAGE_STEP = 5.0F;

    /** 蜜蜂中毒自伤值。 */
    public static final float BEE_POISON_SELF_DAMAGE = 1.0F;

    /** 骆驼回血判定分母。 */
    public static final int CAMEL_REGEN_CHANCE_DENOMINATOR = 900;

    /** 骆驼单次回血量。 */
    public static final float CAMEL_REGEN_AMOUNT = 1.0F;

    /** 猫科步行移速倍率。 */
    public static final double FELINE_WALK_FACTOR = 1.25D;

    /** 猫科疾跑移速倍率。 */
    public static final double FELINE_SPRINT_FACTOR = 1.75D / 1.3D;

    /** 快速游泳水中移速倍率。 */
    public static final double FAST_SWIMMER_WATER_SPEED_FACTOR = 1.5D;

    /** 坐骑类步行移速倍率。 */
    public static final double MOUNT_WALK_FACTOR = 1.2D;

    /** 青蛙陆地移速倍率。 */
    public static final double FROG_LAND_SPEED_FACTOR = 0.4D;

    /** 蛙明灯掉落概率。 */
    public static final float FROGLIGHT_DROP_CHANCE = 0.25F;

    /** 鹦鹉吃曲奇中毒持续刻数。 */
    public static final int PARROT_COOKIE_POISON_TICKS = 900;

    /** 鹦鹉吃曲奇中毒等级。 */
    public static final int PARROT_COOKIE_POISON_AMPLIFIER = 4;

    /** 兔子跳跃提升等级。 */
    public static final int RABBIT_JUMP_AMPLIFIER = 2;

    /** 炽足兽陆地移速倍率。 */
    public static final double STRIDER_LAND_SPEED_FACTOR = 0.5D;

    /** 嗅探兽挖掘持续刻数。 */
    public static final int SNIFF_DIG_TICKS = 100;

    /** 守卫者光束持续刻数。 */
    public static final int GUARDIAN_BEAM_TICKS = 60;
    /** 守卫者光束单次伤害。 */
    public static final float GUARDIAN_BEAM_DAMAGE_STEP = 4.0F;

    /** 疣猪兽击飞竖直速度。 */
    public static final double HOGLIN_LAUNCH_UP = 0.8D;
    /** 疣猪兽击飞水平速度。 */
    public static final double HOGLIN_LAUNCH_HORIZONTAL = 0.45D;

    /** 尸壳饥饿持续刻数。 */
    public static final int HUSK_HUNGER_TICKS = 600;

    /** 幻术师分身数量。 */
    public static final int ILLUSIONER_CLONE_COUNT = 4;
    /** 幻术师分身持续刻数。 */
    public static final int ILLUSIONER_CLONE_TICKS = 200;

    /** 劫掠兽攻击击退力度。 */
    public static final double RAVAGER_KNOCKBACK = 0.6D;

    /** 潜影贝受伤瞬移概率。 */
    public static final float SHULKER_TELEPORT_CHANCE = 0.25F;
    /** 潜影贝瞬移最大距离。 */
    public static final int SHULKER_TELEPORT_RANGE = 8;

    /** 夜间移速倍率。 */
    public static final double NIGHT_SPEED_FACTOR = 1.4D;

    /** 凋灵骷髅凋零持续刻数。 */
    public static final int WITHER_SKELETON_WITHER_TICKS = 200;

    /** 凋灵凋零持续刻数。 */
    public static final int WITHER_WITHER_TICKS = 200;

    /** 末影龙可破坏方块最大硬度。 */
    public static final float ENDER_DRAGON_MAX_BLOCK_HARDNESS = 50.0F;

    /** 末影龙碰撞箱宽度。 */
    public static final float ENDER_DRAGON_WIDTH = 4.0F;
    /** 末影龙碰撞箱高度。 */
    public static final float ENDER_DRAGON_HEIGHT = 3.0F;
    /** 末影龙眼高。 */
    public static final float ENDER_DRAGON_EYE_HEIGHT = 2.5F;

    /** 末影龙破块最小距离。 */
    public static final double ENDER_DRAGON_BREAK_MIN_DISTANCE = 2.0D;
    /** 末影龙破块检测距离。 */
    public static final double ENDER_DRAGON_BREAK_DISTANCE = 6.5D;
    /** 末影龙破块间隔刻数。 */
    public static final int ENDER_DRAGON_BREAK_INTERVAL_TICKS = 1;

    /** 末影龙火球检测距离。 */
    public static final double ENDER_DRAGON_FIREBALL_DISTANCE = 6.5D;

    /** 凋灵身体转向速度。 */
    public static final float WITHER_BODY_YAW_TURN = 0.3F;
    /** 凋灵头部水平最大偏角。 */
    public static final float WITHER_HEAD_YAW_MAX_DEG = 10.0F;
    /** 凋灵头部俯仰最大偏角。 */
    public static final float WITHER_HEAD_PITCH_MAX_DEG = 40.0F;
    /** 凋灵头部视线最大偏移。 */
    public static final float WITHER_HEAD_MAX_VIEW_OFFSET = 50.0F;

    /** 末影龙待机振翅幅度。 */
    public static final float ENDER_DRAGON_IDLE_FLAP = 0.02F;
    /** 末影龙振翅最大幅度。 */
    public static final float ENDER_DRAGON_FLAP_MAX = 0.06F;

    /** 玩家上一 tick 是否处于骆驼卧姿，用于检测松开潜行的上升沿。 */
    private static final Map<Integer, Boolean> CAMEL_WAS_SITTING = new HashMap<>();

    /** 玩家骆驼起身动画剩余刻数，按玩家实体 id 索引。 */
    private static final Map<Integer, Integer> CAMEL_RISE_TICKS = new HashMap<>();

    /** 禁止实例化。 */
    private MorphTraits() {
    }

    /**
     * 注册同类免战规则。
     * <p>
     * 供其他模组扩展，返回 true 表示无视该玩家；仅在玩家无敌意时生效，内置同类判定始终生效。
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
     * @return 可飞行返回 true，否则返回 false
     */
    public static boolean canFly(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.CAN_FLY);
    }

    /**
     * 判断该生物类型是否在白天阳光下燃烧。
     *
     * @param type 生物实体类型
     * @return 会燃烧返回 true，否则返回 false
     */
    public static boolean burnsInDaylight(EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.BURNS_IN_DAYLIGHT);
    }

    /**
     * 判断该生物类型是否在高温群系持续受伤。
     *
     * @param type 生物实体类型
     * @return 会受高温伤害返回 true，否则返回 false
     */
    public static boolean meltsInHotBiome(EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.MELTS_IN_HOT_BIOME);
    }

    /**
     * 判断该生物类型形变后是否获得虚拟夜视。
     * <p>
     * 由 transformation:night_vision 标签驱动，数据包可追加生物。
     *
     * @param type 生物实体类型，可为 null
     * @return 获得夜视返回 true，否则返回 false
     */
    public static boolean hasNightVision(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.NIGHT_VISION);
    }

    /**
     * 判断该生物类型形变后是否获得虚拟缓降。
     *
     * @param type 生物实体类型，可为 null
     * @return 获得缓降返回 true，否则返回 false
     */
    public static boolean hasSlowFalling(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.SLOW_FALLING);
    }

    /**
     * 判断该生物类型形变后是否拥有水陆两栖速度调整。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 amphibious_speed 标签返回 true，否则返回 false
     */
    public static boolean hasAmphibiousSpeed(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.AMPHIBIOUS_SPEED);
    }

    /**
     * 判断该生物类型形变后是否免疫挖掘疲劳。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 mining_fatigue_immune 标签返回 true，否则返回 false
     */
    public static boolean miningFatigueImmune(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.MINING_FATIGUE_IMMUNE);
    }

    /**
     * 判断该生物类型形变后是否拥有击杀触发生命恢复的被动。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 kill_regeneration 标签返回 true，否则返回 false
     */
    public static boolean killRegeneration(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.KILL_REGENERATION);
    }

    /**
     * 判断该生物类型形变后是否攻击命中附带中毒。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean poisonOnAttack(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.POISON_ON_ATTACK);
    }

    /**
     * 判断该生物类型形变后是否缓慢自动回血。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean camelRegeneration(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.CAMEL_REGENERATION);
    }

    /**
     * 判断该生物类型形变后是否拥有猫科三件套被动。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean isFeline(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.CAT_TRAITS);
    }

    /**
     * 判断该生物类型形变后是否在陆地扑腾乱蹦。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean flopsOnLand(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FLOPS_ON_LAND);
    }

    /**
     * 判断该生物类型形变后是否水中游速提升。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean fastSwimmer(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FAST_SWIMMER);
    }

    /**
     * 判断该生物类型形变后是否拥有坐骑类移速加成。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasMountSpeed(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.MOUNT_SPEED);
    }

    /**
     * 判断该生物类型形变后是否免疫甜浆果丛与细雪负面效果。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasFoxTerrain(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FOX_TERRAIN);
    }

    /**
     * 判断该生物类型形变后是否拥有青蛙陆地动作与蛙明灯掉落。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasFrogTraits(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.FROG_TRAITS);
    }

    /**
     * 判断该生物类型形变后是否会在唱片机播放时跳舞、且吃曲奇会中毒。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasParrotTraits(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.PARROT_TRAITS);
    }

    /**
     * 判断该生物类型形变后是否获得跳跃提升 3。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasRabbitJump(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.RABBIT_JUMP);
    }

    /**
     * 判断该生物类型形变后是否行走留下雪片。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasSnowTrails(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.SNOW_TRAILS);
    }

    /**
     * 判断该生物类型形变后是否离开岩浆会寒颤发紫、熔岩外移速减半。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasStriderTraits(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.STRIDER_TRAITS);
    }

    /**
     * 判断该生物类型形变后是否交易降价 20%。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasVillagerDiscount(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.VILLAGER_DISCOUNT);
    }

    /**
     * 判断该生物类型形变后是否交易涨价 10%。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasWandererMarkup(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.WANDERER_MARKUP);
    }

    /**
     * 判断该生物类型形变后是否可贴墙攀爬。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasSpiderClimb(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.SPIDER_CLIMB);
    }

    /**
     * 判断该生物类型形变后是否攻击必定附加 30 秒中毒。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasCaveSpiderPoison(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.CAVE_SPIDER_POISON);
    }

    /**
     * 判断该生物类型形变后是否免疫除风弹外的弹射物直接伤害。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasBreezeProjectileImmune(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.BREEZE_PROJECTILE_IMMUNE);
    }

    /**
     * 判断该生物类型形变后是否攻击抛飞目标并自带 60% 击退抗性。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasHoglinLaunch(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HOGLIN_LAUNCH);
    }

    /**
     * 判断该生物类型形变后是否攻击附加 30 秒饥饿。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasHuskHunger(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HUSK_HUNGER);
    }

    /**
     * 判断该生物类型形变后是否攻击击退目标 6 格。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasRavagerKnockback(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.RAVAGER_KNOCKBACK);
    }

    /**
     * 判断该生物类型形变后是否免疫弹射物直接伤害。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasShulkerProjectileImmune(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.SHULKER_PROJECTILE_IMMUNE);
    }

    /**
     * 判断该生物类型形变后是否受伤有概率随机瞬移。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasShulkerTeleportOnHurt(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.SHULKER_TELEPORT_ON_HURT);
    }

    /**
     * 判断该生物类型形变后是否夜晚移速提升。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasNightSpeedBoost(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.NIGHT_SPEED_BOOST);
    }

    /**
     * 判断该生物类型形变后是否攻击施加 1 级凋零。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasWitherSkeletonWither(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.WITHER_SKELETON_WITHER);
    }

    /**
     * 判断该生物类型形变后是否飞行时破坏前方低硬度方块。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasEnderDragonBreak(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.ENDER_DRAGON_BREAK);
    }

    /**
     * 判断该生物类型形变后是否攻击施加 2 级凋零。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasWitherWither(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.WITHER_WITHER);
    }

    /**
     * 判断该生物类型形变后是否按原版凋灵的飞行惯性与身体转向移动。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中标签返回 true，否则返回 false
     */
    public static boolean hasWitherFlight(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.WITHER_FLIGHT);
    }

    /**
     * 判断玩家身体四周是否紧贴实心墙。
     * <p>
     * 碰撞箱水平外扩 0.1 格、竖直内缩 0.1 格，检查边缘是否存在挡路方块。
     *
     * @param player 玩家
     * @return 贴着实心墙返回 true，否则返回 false
     */
    public static boolean isNextToWall(Player player) {
        var box = player.getBoundingBox();
        int minX = net.minecraft.util.Mth.floor(box.minX - 0.1D);
        int maxX = net.minecraft.util.Mth.floor(box.maxX + 0.1D);
        int minY = net.minecraft.util.Mth.floor(box.minY + 0.1D);
        int maxY = net.minecraft.util.Mth.floor(box.maxY - 0.1D);
        int minZ = net.minecraft.util.Mth.floor(box.minZ - 0.1D);
        int maxZ = net.minecraft.util.Mth.floor(box.maxZ + 0.1D);
        Level level = player.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    boolean edge = x == minX || x == maxX || z == minZ || z == maxZ;
                    if (!edge) {
                        continue;
                    }
                    if (level.getBlockState(pos.set(x, y, z)).blocksMotion()) {
                        return true;
                    }
                }
            }
        }
        return false;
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
     * 判断该生物类型是否需要在详情里显示被动能力提示。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 has_passive 标签返回 true，否则返回 false
     */
    public static boolean hasPassiveHint(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HAS_PASSIVE);
    }

    /**
     * 判断该生物类型是否需要在详情里显示技能提示。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 has_ability 标签返回 true，否则返回 false
     */
    public static boolean hasAbilityHint(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HAS_ABILITY);
    }

    /**
     * 判断该生物类型是否需要在详情里显示额外动作提示。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 has_extra_action 标签返回 true，否则返回 false
     */
    public static boolean hasExtraActionHint(@Nullable EntityType<?> type) {
        return MODEntityTags.has(type, MODEntityTags.HAS_EXTRA_ACTION);
    }

    /**
     * 判断玩家当前是否形变为美西螈。
     * <p>
     * 美西螈形变有独立的水陆移速、氧气与干涸规则，服务端与客户端共用此判定。
     *
     * @param player 玩家实例，可为 null
     * @return 形变为美西螈返回 true，否则返回 false
     */
    public static boolean isAxolotl(@Nullable Player player) {
        return player != null && currentType(player) == EntityType.AXOLOTL;
    }

    /**
     * 判断玩家当前是否处于犰狳蜷缩状态。
     * <p>
     * 条件为犰狳形变、按住潜行且不是旁观者；蜷缩时减伤并禁止自主移动。
     *
     * @param player 玩家实例，可为 null
     * @return 处于犰狳蜷缩状态返回 true，否则返回 false
     */
    public static boolean isArmadilloCurled(@Nullable Player player) {
        return player != null && player.isShiftKeyDown() && !player.isSpectator()
                && currentType(player) == EntityType.ARMADILLO;
    }

    /**
     * 判断玩家当前是否处于骆驼卧下状态。
     * <p>
     * 条件为骆驼形变、按住潜行、不在飞行且不是旁观者；卧下时不能移动，尺寸换成坐姿。
     *
     * @param player 玩家实例，可为 null
     * @return 处于骆驼卧下状态返回 true，否则返回 false
     */
    public static boolean isCamelSitting(@Nullable Player player) {
        return player != null && player.isShiftKeyDown() && !player.isSpectator() && !player.getAbilities().flying
                && currentType(player) == EntityType.CAMEL;
    }

    /**
     * 推进骆驼形变玩家的起身计时器，每 tick 调用一次。
     * <p>
     * 松开潜行时启动 CAMEL_STANDUP_TICKS 起身动画，期间按卧姿处理碰撞箱并锁定水平移动。
     * 服务端与客户端各自维护计时器。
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
     * @return 起身动画未结束返回 true，否则返回 false
     */
    public static boolean isCamelRising(@Nullable Player player) {
        return player != null && CAMEL_RISE_TICKS.getOrDefault(player.getId(), 0) > 0;
    }

    /**
     * 汇总该生物类型形变后实际拥有的被动能力本地化键。
     * <p>
     * 按生效的特性标签与类型推导，顺序固定；岸上窒息优先于通用水下呼吸，
     * 美西螈与仅打 has_passive 标签的情况不重复添加说明。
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
        if (hasSpiderClimb(type)) {
            keys.add("transformation.passive.spider_climb");
        }
        if (hasCaveSpiderPoison(type)) {
            keys.add("transformation.passive.cave_spider_poison");
        }
        if (hasBreezeProjectileImmune(type)) {
            keys.add("transformation.passive.breeze_projectile_immune");
        }
        if (hasHoglinLaunch(type)) {
            keys.add("transformation.passive.hoglin_launch");
        }
        if (hasHuskHunger(type)) {
            keys.add("transformation.passive.husk_hunger");
        }
        if (hasRavagerKnockback(type)) {
            keys.add("transformation.passive.ravager_knockback");
        }
        if (hasShulkerProjectileImmune(type)) {
            keys.add("transformation.passive.shulker_projectile_immune");
        }
        if (hasShulkerTeleportOnHurt(type)) {
            keys.add("transformation.passive.shulker_teleport");
        }
        if (hasNightSpeedBoost(type)) {
            keys.add("transformation.passive.night_speed_boost");
        }
        if (hasWitherSkeletonWither(type)) {
            keys.add("transformation.passive.wither_skeleton_wither");
        }
        if (hasEnderDragonBreak(type)) {
            keys.add("transformation.passive.ender_dragon_break");
        }
        if (hasWitherWither(type)) {
            keys.add("transformation.passive.wither_wither");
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
        return keys;
    }

    /**
     * 取玩家当前形变的实体类型。
     * <p>
     * 未形变、定义在数据包重载后失效或世界尚未就绪时返回 null，调用方需自行判空。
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
     *
     * @param type 生物实体类型
     * @return 该生物的实体尺寸，自带眼高
     */
    public static EntityDimensions dimensions(EntityType<?> type) {
        if (hasEnderDragonBreak(type)) {
            return EntityDimensions.scalable(ENDER_DRAGON_WIDTH, ENDER_DRAGON_HEIGHT)
                    .withEyeHeight(ENDER_DRAGON_EYE_HEIGHT);
        }
        return type.getDimensions();
    }

    /**
     * 判断该生物类型是否免疫火焰与岩浆伤害。
     *
     * @param type 生物实体类型
     * @return 免疫火焰返回 true，否则返回 false
     */
    public static boolean fireImmune(EntityType<?> type) {
        return type.fireImmune();
    }

    /**
     * 判断该生物类型是否可以在水下呼吸。
     *
     * @param type 生物实体类型
     * @return 可以水下呼吸返回 true，否则返回 false
     */
    public static boolean canBreatheUnderwater(EntityType<?> type) {
        return type.is(EntityTypeTags.CAN_BREATHE_UNDER_WATER);
    }

    /**
     * 判断该生物类型形变后是否岸上窒息、水中不窒息。
     *
     * @param type 生物实体类型，可为 null
     * @return 命中 drowns_on_land 标签返回 true，否则返回 false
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
     * @return 命中 undrownable 标签返回 true，否则返回 false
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
     * @return 当前形变开启了该联动返回 true，否则返回 false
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
     * @return 怕水返回 true，否则返回 false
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
     * @return 应当无视该玩家返回 true，否则返回 false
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
