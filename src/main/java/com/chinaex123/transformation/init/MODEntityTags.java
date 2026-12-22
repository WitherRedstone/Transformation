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
