package com.chinaex123.transformation.init;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

public final class MODEntityTags {

    /** 白天阳光会燃烧的生物标签。 */
    public static final TagKey<EntityType<?>> BURNS_IN_DAYLIGHT = tag("burns_in_daylight");

    /** 接触水会受伤的生物标签。 */
    public static final TagKey<EntityType<?>> WATER_SENSITIVE = tag("water_sensitive");

    /** 在高温群系会持续受伤的生物标签。 */
    public static final TagKey<EntityType<?>> MELTS_IN_HOT_BIOME = tag("melts_in_hot_biome");

    /** 形变后可获得飞行能力的生物标签。 */
    public static final TagKey<EntityType<?>> CAN_FLY = tag("can_fly");

    /** 形变后岸上会窒息、水中不会窒息的生物标签。 */
    public static final TagKey<EntityType<?>> DROWNS_ON_LAND = tag("drowns_on_land");

    /** 形变后岸上和水中都不会窒息的生物标签。 */
    public static final TagKey<EntityType<?>> UNDROWNABLE = tag("undrownable");

    /** 形变后获得虚拟夜视的生物标签，替代此前写死的蝙蝠类型判断。 */
    public static final TagKey<EntityType<?>> NIGHT_VISION = tag("night_vision");

    /** 形变后获得虚拟缓降的生物标签，替代此前写死的鸡类型判断。 */
    public static final TagKey<EntityType<?>> SLOW_FALLING = tag("slow_falling");

    /** 形变后陆地移速减半、水中游速提升的生物标签，如海龟。 */
    public static final TagKey<EntityType<?>> AMPHIBIOUS_SPEED = tag("amphibious_speed");

    /** 形变后不会获得挖掘疲劳的生物标签。 */
    public static final TagKey<EntityType<?>> MINING_FATIGUE_IMMUNE = tag("mining_fatigue_immune");

    /** 形变后每次击杀生物都有概率获得生命恢复的生物标签。 */
    public static final TagKey<EntityType<?>> KILL_REGENERATION = tag("kill_regeneration");

    /** 形变后攻击命中时有概率使目标中毒并自伤的生物标签。 */
    public static final TagKey<EntityType<?>> POISON_ON_ATTACK = tag("poison_on_attack");

    /** 形变后每游戏刻有概率缓慢回血的生物标签。 */
    public static final TagKey<EntityType<?>> CAMEL_REGENERATION = tag("camel_regeneration");

    /** 形变后驱赶苦力怕与幻翼、可见隐身生物并提升移速的猫科标签。 */
    public static final TagKey<EntityType<?>> CAT_TRAITS = tag("cat_traits");

    /** 形变后在陆地扑腾乱蹦的鱼类标签。 */
    public static final TagKey<EntityType<?>> FLOPS_ON_LAND = tag("flops_on_land");

    /** 形变后水中游速提升的生物标签。 */
    public static final TagKey<EntityType<?>> FAST_SWIMMER = tag("fast_swimmer");

    /** 形变后步行移速提升 20% 的坐骑类标签。 */
    public static final TagKey<EntityType<?>> MOUNT_SPEED = tag("mount_speed");

    /** 形变后免疫甜浆果丛与细雪负面效果的狐狸标签。 */
    public static final TagKey<EntityType<?>> FOX_TERRAIN = tag("fox_terrain");

    /** 形变后陆地慢走、腮部鼓动、潜行伸舌的青蛙标签。 */
    public static final TagKey<EntityType<?>> FROG_TRAITS = tag("frog_traits");

    /** 形变后在唱片机开始播放时跳舞、且吃曲奇会中毒的鹦鹉标签。 */
    public static final TagKey<EntityType<?>> PARROT_TRAITS = tag("parrot_traits");

    /** 形变后获得跳跃提升 3 的兔子标签。 */
    public static final TagKey<EntityType<?>> RABBIT_JUMP = tag("rabbit_jump");

    /** 形变后行走会在地面留下雪片的雪傀儡标签。 */
    public static final TagKey<EntityType<?>> SNOW_TRAILS = tag("snow_trails");

    /** 形变后离开岩浆会寒颤发紫、熔岩外移速减半的炽足兽标签。 */
    public static final TagKey<EntityType<?>> STRIDER_TRAITS = tag("strider_traits");

    /** 形变后与村民/流浪商人交易更便宜的村民标签。 */
    public static final TagKey<EntityType<?>> VILLAGER_DISCOUNT = tag("villager_discount");

    /** 形变后与村民/流浪商人交易更贵的流浪商人标签。 */
    public static final TagKey<EntityType<?>> WANDERER_MARKUP = tag("wanderer_markup");

    /** 形变后可贴墙攀爬的蜘蛛类标签。 */
    public static final TagKey<EntityType<?>> SPIDER_CLIMB = tag("spider_climb");

    /** 形变后攻击生物必定附加 30 秒中毒的洞穴蜘蛛标签。 */
    public static final TagKey<EntityType<?>> CAVE_SPIDER_POISON = tag("cave_spider_poison");

    /** 形变后免疫除风弹以外弹射物直接伤害的旋风人标签。 */
    public static final TagKey<EntityType<?>> BREEZE_PROJECTILE_IMMUNE = tag("breeze_projectile_immune");

    /** 形变后攻击把目标抛飞 4 格高并击退 4 格、自带 60% 击退抗性的疣猪兽类标签。 */
    public static final TagKey<EntityType<?>> HOGLIN_LAUNCH = tag("hoglin_launch");

    /** 形变后攻击给目标施加 30 秒饥饿的尸壳标签。 */
    public static final TagKey<EntityType<?>> HUSK_HUNGER = tag("husk_hunger");

    /** 形变后攻击把目标击退 6 格的劫掠兽标签。 */
    public static final TagKey<EntityType<?>> RAVAGER_KNOCKBACK = tag("ravager_knockback");

    /** 形变后免疫弹射物直接伤害的潜影贝标签。 */
    public static final TagKey<EntityType<?>> SHULKER_PROJECTILE_IMMUNE = tag("shulker_projectile_immune");

    /** 形变后受伤有概率随机瞬移到附近的潜影贝标签。 */
    public static final TagKey<EntityType<?>> SHULKER_TELEPORT_ON_HURT = tag("shulker_teleport_on_hurt");

    /** 形变后夜晚移速提升 40% 的骷髅马标签。 */
    public static final TagKey<EntityType<?>> NIGHT_SPEED_BOOST = tag("night_speed_boost");

    /** 形变后攻击施加 10 秒 1 级凋零的凋零骷髅标签。 */
    public static final TagKey<EntityType<?>> WITHER_SKELETON_WITHER = tag("wither_skeleton_wither");

    /** 形变后飞行时破坏前方低硬度方块的末影龙标签。 */
    public static final TagKey<EntityType<?>> ENDER_DRAGON_BREAK = tag("ender_dragon_break");

    /** 形变后攻击施加 10 秒 2 级凋零的凋灵标签。 */
    public static final TagKey<EntityType<?>> WITHER_WITHER = tag("wither_wither");

    /** 形变后按原版凋灵飞行惯性移动且身体朝速度转向的标签。 */
    public static final TagKey<EntityType<?>> WITHER_FLIGHT = tag("wither_flight");

    /** 详情界面显示“该生物拥有被动能力”的生物标签，新增形变只需加入该标签即可显示。 */
    public static final TagKey<EntityType<?>> HAS_PASSIVE = tag("has_passive");

    /** 详情界面显示“该生物拥有技能”的生物标签，新增形变只需加入该标签即可显示。 */
    public static final TagKey<EntityType<?>> HAS_ABILITY = tag("has_ability");

    /** 详情界面显示“该生物拥有额外动作”的生物标签，如悦灵的抱持物品与唱片机跳舞。 */
    public static final TagKey<EntityType<?>> HAS_EXTRA_ACTION = tag("has_extra_action");

    /**
     * 创建本模组命名空间下的实体类型标签键。
     *
     * @param path 标签路径
     * @return 对应的实体类型标签键
     */
    public static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Transformation.MODID, path));
    }

    /**
     * 安全判断实体类型是否命中标签，供客户端与服务端共用。
     *
     * @param type 实体类型，可为 null
     * @param key  标签键
     * @return 命中返回 true，类型为 null 时返回 false
     */
    public static boolean has(@Nullable EntityType<?> type, TagKey<EntityType<?>> key) {
        return type != null && type.is(key);
    }
}
