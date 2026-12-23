package com.chinaex123.transformation.data;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.init.MODEntityTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class MODEntityTagsProvider extends EntityTypeTagsProvider {

    /** 白天阳光燃烧：与火焰免疫不同，这里只收会真正着火的生物。 */
    private static final List<EntityType<?>> BURNS_IN_DAYLIGHT = List.of(
            EntityType.BOGGED, EntityType.SKELETON, EntityType.STRAY, EntityType.ZOMBIE,
            EntityType.ZOMBIE_VILLAGER, EntityType.DROWNED, EntityType.PHANTOM);

    /** 接触水受伤。 */
    private static final List<EntityType<?>> WATER_SENSITIVE = List.of(
            EntityType.BLAZE, EntityType.ENDERMAN, EntityType.STRIDER, EntityType.SNOW_GOLEM);

    /** 高温群系受伤。 */
    private static final List<EntityType<?>> MELTS_IN_HOT_BIOME = List.of(EntityType.SNOW_GOLEM);

    /** 形变后保留飞行能力。 */
    private static final List<EntityType<?>> CAN_FLY = List.of(
            EntityType.ALLAY, EntityType.BAT, EntityType.BEE, EntityType.BLAZE,
            EntityType.BREEZE, EntityType.ENDER_DRAGON, EntityType.GHAST, EntityType.PARROT,
            EntityType.PHANTOM, EntityType.VEX, EntityType.WITHER);

    /** 岸上窒息、水中不窒息的水生生物。 */
    private static final List<EntityType<?>> DROWNS_ON_LAND = List.of(
            EntityType.AXOLOTL, EntityType.COD, EntityType.DOLPHIN, EntityType.ELDER_GUARDIAN,
            EntityType.GLOW_SQUID, EntityType.GUARDIAN, EntityType.PUFFERFISH, EntityType.SALMON,
            EntityType.SQUID, EntityType.TADPOLE, EntityType.TROPICAL_FISH, EntityType.TURTLE);

    /** 虚拟夜视。 */
    private static final List<EntityType<?>> NIGHT_VISION = List.of(EntityType.BAT);

    /** 虚拟缓降。 */
    private static final List<EntityType<?>> SLOW_FALLING = List.of(EntityType.CHICKEN);

    /** 水陆两栖速度：陆地移速减半、水中游速提升 50%。 */
    private static final List<EntityType<?>> AMPHIBIOUS_SPEED = List.of(EntityType.TURTLE);

    /** 免疫挖掘疲劳。 */
    private static final List<EntityType<?>> MINING_FATIGUE_IMMUNE = List.of(EntityType.AXOLOTL);

    /** 击杀生物后有概率获得生命恢复。 */
    private static final List<EntityType<?>> KILL_REGENERATION = List.of(EntityType.AXOLOTL);

    /** 攻击命中后概率使目标中毒并自伤。 */
    private static final List<EntityType<?>> POISON_ON_ATTACK = List.of(EntityType.BEE);

    /** 每游戏刻有概率缓慢回血。 */
    private static final List<EntityType<?>> CAMEL_REGENERATION = List.of(EntityType.CAMEL);

    /** 猫科三件套：驱赶苦力怕与幻翼、可见隐身生物、提升移速。 */
    private static final List<EntityType<?>> CAT_TRAITS = List.of(EntityType.CAT, EntityType.OCELOT);

    /** 陆地扑腾乱蹦的鱼类。 */
    private static final List<EntityType<?>> FLOPS_ON_LAND = List.of(
            EntityType.COD, EntityType.PUFFERFISH, EntityType.SALMON, EntityType.TROPICAL_FISH, EntityType.TADPOLE);

    /** 水中游速提升 50%。 */
    private static final List<EntityType<?>> FAST_SWIMMER = List.of(EntityType.DOLPHIN);

    /** 步行移速提升 20%。 */
    private static final List<EntityType<?>> MOUNT_SPEED = List.of(
            EntityType.DONKEY, EntityType.HORSE, EntityType.MULE);

    /** 甜浆果丛与细雪免负面效果。 */
    private static final List<EntityType<?>> FOX_TERRAIN = List.of(EntityType.FOX);

    /** 青蛙陆地慢走与动画、蛙明灯掉落。 */
    private static final List<EntityType<?>> FROG_TRAITS = List.of(EntityType.FROG);

    /** 带 JSON 额外被动说明的内置形变。 */
    private static final List<EntityType<?>> JSON_PASSIVE = List.of(
            EntityType.ARMADILLO, EntityType.AXOLOTL, EntityType.CAMEL, EntityType.CHICKEN);

    /** 鹦鹉：唱片机开始播放时跳舞，吃曲奇会中毒。 */
    private static final List<EntityType<?>> PARROT_TRAITS = List.of(EntityType.PARROT);

    /** 兔子：跳跃提升 3。 */
    private static final List<EntityType<?>> RABBIT_JUMP = List.of(EntityType.RABBIT);

    /** 雪傀儡：行走留下雪片。 */
    private static final List<EntityType<?>> SNOW_TRAILS = List.of(EntityType.SNOW_GOLEM);

    /** 炽足兽：离开岩浆寒颤发紫、熔岩外移速减半。 */
    private static final List<EntityType<?>> STRIDER_TRAITS = List.of(EntityType.STRIDER);

    /** 村民：交易降价 20%。 */
    private static final List<EntityType<?>> VILLAGER_DISCOUNT = List.of(EntityType.VILLAGER);

    /** 流浪商人：交易涨价 10%。 */
    private static final List<EntityType<?>> WANDERER_MARKUP = List.of(EntityType.WANDERING_TRADER);

    /** 蜘蛛类：贴墙攀爬。 */
    private static final List<EntityType<?>> SPIDER_CLIMB = List.of(
            EntityType.SPIDER, EntityType.CAVE_SPIDER);

    /** 洞穴蜘蛛：攻击生物必定附加 30 秒中毒。 */
    private static final List<EntityType<?>> CAVE_SPIDER_POISON = List.of(EntityType.CAVE_SPIDER);

    /** 旋风人：免疫除风弹以外的弹射物直接伤害。 */
    private static final List<EntityType<?>> BREEZE_PROJECTILE_IMMUNE = List.of(EntityType.BREEZE);

    /** 疣猪兽与僵尸疣猪兽：攻击抛飞并自带 60% 击退抗性。 */
    private static final List<EntityType<?>> HOGLIN_LAUNCH = List.of(
            EntityType.HOGLIN, EntityType.ZOGLIN);

    /** 尸壳：攻击附加 30 秒饥饿。 */
    private static final List<EntityType<?>> HUSK_HUNGER = List.of(EntityType.HUSK);

    /** 劫掠兽：攻击击退 6 格。 */
    private static final List<EntityType<?>> RAVAGER_KNOCKBACK = List.of(EntityType.RAVAGER);

    /** 潜影贝：免疫弹射物直接伤害。 */
    private static final List<EntityType<?>> SHULKER_PROJECTILE_IMMUNE = List.of(EntityType.SHULKER);

    /** 潜影贝：受伤后有概率随机瞬移到附近。 */
    private static final List<EntityType<?>> SHULKER_TELEPORT_ON_HURT = List.of(EntityType.SHULKER);

    /** 骷髅马：夜晚移速提升 40%。 */
    private static final List<EntityType<?>> NIGHT_SPEED_BOOST = List.of(EntityType.SKELETON_HORSE);

    /** 凋零骷髅：攻击施加 10 秒 1 级凋零。 */
    private static final List<EntityType<?>> WITHER_SKELETON_WITHER = List.of(EntityType.WITHER_SKELETON);

    /** 末影龙：飞行时破坏前方硬度低于黑曜石的方块。 */
    private static final List<EntityType<?>> ENDER_DRAGON_BREAK = List.of(EntityType.ENDER_DRAGON);

    /** 凋灵：攻击施加 10 秒 2 级凋零。 */
    private static final List<EntityType<?>> WITHER_WITHER = List.of(EntityType.WITHER);

    /** 凋灵：按原版飞行惯性移动、身体朝速度转向。 */
    private static final List<EntityType<?>> WITHER_FLIGHT = List.of(EntityType.WITHER);

    /** 带技能的内置形变，按实体类型去重。 */
    private static final List<EntityType<?>> HAS_ABILITY = List.of(
            EntityType.ARMADILLO, EntityType.AXOLOTL, EntityType.BLAZE, EntityType.BOGGED,
            EntityType.BREEZE, EntityType.CHICKEN, EntityType.COW, EntityType.CREEPER,
            EntityType.DOLPHIN, EntityType.ELDER_GUARDIAN, EntityType.ENDER_DRAGON, EntityType.ENDERMAN,
            EntityType.ENDERMITE, EntityType.EVOKER, EntityType.GHAST, EntityType.GOAT, EntityType.GUARDIAN,
            EntityType.ILLUSIONER, EntityType.LLAMA, EntityType.MOOSHROOM,
            EntityType.SHULKER, EntityType.SHEEP, EntityType.SKELETON, EntityType.SNIFFER,
            EntityType.SNOW_GOLEM, EntityType.STRAY, EntityType.TRADER_LLAMA,
            EntityType.WARDEN, EntityType.WITCH, EntityType.WITHER);

    public MODEntityTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                                 ExistingFileHelper existingFileHelper) {
        super(output, lookup, Transformation.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        addAll(MODEntityTags.BURNS_IN_DAYLIGHT, BURNS_IN_DAYLIGHT);
        addAll(MODEntityTags.WATER_SENSITIVE, WATER_SENSITIVE);
        addAll(MODEntityTags.MELTS_IN_HOT_BIOME, MELTS_IN_HOT_BIOME);
        addAll(MODEntityTags.CAN_FLY, CAN_FLY);
        addAll(MODEntityTags.DROWNS_ON_LAND, DROWNS_ON_LAND);
        tag(MODEntityTags.UNDROWNABLE);

        addAll(MODEntityTags.NIGHT_VISION, NIGHT_VISION);
        addAll(MODEntityTags.SLOW_FALLING, SLOW_FALLING);
        addAll(MODEntityTags.AMPHIBIOUS_SPEED, AMPHIBIOUS_SPEED);
        addAll(MODEntityTags.MINING_FATIGUE_IMMUNE, MINING_FATIGUE_IMMUNE);
        addAll(MODEntityTags.KILL_REGENERATION, KILL_REGENERATION);
        addAll(MODEntityTags.POISON_ON_ATTACK, POISON_ON_ATTACK);
        addAll(MODEntityTags.CAMEL_REGENERATION, CAMEL_REGENERATION);
        addAll(MODEntityTags.CAT_TRAITS, CAT_TRAITS);
        addAll(MODEntityTags.FLOPS_ON_LAND, FLOPS_ON_LAND);
        addAll(MODEntityTags.FAST_SWIMMER, FAST_SWIMMER);
        addAll(MODEntityTags.MOUNT_SPEED, MOUNT_SPEED);
        addAll(MODEntityTags.FOX_TERRAIN, FOX_TERRAIN);
        addAll(MODEntityTags.FROG_TRAITS, FROG_TRAITS);
        addAll(MODEntityTags.PARROT_TRAITS, PARROT_TRAITS);
        addAll(MODEntityTags.RABBIT_JUMP, RABBIT_JUMP);
        addAll(MODEntityTags.SNOW_TRAILS, SNOW_TRAILS);
        addAll(MODEntityTags.STRIDER_TRAITS, STRIDER_TRAITS);
        addAll(MODEntityTags.VILLAGER_DISCOUNT, VILLAGER_DISCOUNT);
        addAll(MODEntityTags.WANDERER_MARKUP, WANDERER_MARKUP);
        addAll(MODEntityTags.SPIDER_CLIMB, SPIDER_CLIMB);
        addAll(MODEntityTags.CAVE_SPIDER_POISON, CAVE_SPIDER_POISON);
        addAll(MODEntityTags.BREEZE_PROJECTILE_IMMUNE, BREEZE_PROJECTILE_IMMUNE);
        addAll(MODEntityTags.HOGLIN_LAUNCH, HOGLIN_LAUNCH);
        addAll(MODEntityTags.HUSK_HUNGER, HUSK_HUNGER);
        addAll(MODEntityTags.RAVAGER_KNOCKBACK, RAVAGER_KNOCKBACK);
        addAll(MODEntityTags.SHULKER_PROJECTILE_IMMUNE, SHULKER_PROJECTILE_IMMUNE);
        addAll(MODEntityTags.SHULKER_TELEPORT_ON_HURT, SHULKER_TELEPORT_ON_HURT);
        addAll(MODEntityTags.NIGHT_SPEED_BOOST, NIGHT_SPEED_BOOST);
        addAll(MODEntityTags.WITHER_SKELETON_WITHER, WITHER_SKELETON_WITHER);
        addAll(MODEntityTags.ENDER_DRAGON_BREAK, ENDER_DRAGON_BREAK);
        addAll(MODEntityTags.WITHER_WITHER, WITHER_WITHER);
        addAll(MODEntityTags.WITHER_FLIGHT, WITHER_FLIGHT);

        Set<EntityType<?>> passive = new LinkedHashSet<>();
        passive.addAll(NIGHT_VISION);
        passive.addAll(SLOW_FALLING);
        passive.addAll(AMPHIBIOUS_SPEED);
        passive.addAll(MINING_FATIGUE_IMMUNE);
        passive.addAll(KILL_REGENERATION);
        passive.addAll(POISON_ON_ATTACK);
        passive.addAll(CAMEL_REGENERATION);
        passive.addAll(CAT_TRAITS);
        passive.addAll(FAST_SWIMMER);
        passive.addAll(MOUNT_SPEED);
        passive.addAll(FOX_TERRAIN);
        passive.addAll(FROG_TRAITS);
        passive.addAll(PARROT_TRAITS);
        passive.addAll(RABBIT_JUMP);
        passive.addAll(SNOW_TRAILS);
        passive.addAll(STRIDER_TRAITS);
        passive.addAll(VILLAGER_DISCOUNT);
        passive.addAll(WANDERER_MARKUP);
        passive.addAll(SPIDER_CLIMB);
        passive.addAll(CAVE_SPIDER_POISON);
        passive.addAll(BREEZE_PROJECTILE_IMMUNE);
        passive.addAll(HOGLIN_LAUNCH);
        passive.addAll(HUSK_HUNGER);
        passive.addAll(RAVAGER_KNOCKBACK);
        passive.addAll(SHULKER_PROJECTILE_IMMUNE);
        passive.addAll(SHULKER_TELEPORT_ON_HURT);
        passive.addAll(NIGHT_SPEED_BOOST);
        passive.addAll(WITHER_SKELETON_WITHER);
        passive.addAll(ENDER_DRAGON_BREAK);
        passive.addAll(WITHER_WITHER);
        passive.addAll(CAN_FLY);
        passive.addAll(DROWNS_ON_LAND);
        passive.addAll(WATER_SENSITIVE);
        passive.addAll(BURNS_IN_DAYLIGHT);
        passive.addAll(MELTS_IN_HOT_BIOME);
        passive.addAll(JSON_PASSIVE);
        BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(type -> type.getCategory() != MobCategory.MISC && type.fireImmune())
                .forEach(passive::add);
        addAll(MODEntityTags.HAS_PASSIVE, passive);

        addAll(MODEntityTags.HAS_ABILITY, HAS_ABILITY);

        tag(MODEntityTags.HAS_EXTRA_ACTION).add(EntityType.ALLAY);
        tag(MODEntityTags.HAS_EXTRA_ACTION).add(EntityType.FOX);
    }

    private void addAll(net.minecraft.tags.TagKey<EntityType<?>> key, java.util.Collection<EntityType<?>> types) {
        var appender = tag(key);
        for (EntityType<?> type : types) {
            appender.add(type);
        }
    }
}
