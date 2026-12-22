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
            EntityType.SKELETON, EntityType.STRAY, EntityType.ZOMBIE,
            EntityType.ZOMBIE_VILLAGER, EntityType.DROWNED, EntityType.PHANTOM);

    /** 接触水受伤。 */
    private static final List<EntityType<?>> WATER_SENSITIVE = List.of(
            EntityType.BLAZE, EntityType.ENDERMAN, EntityType.STRIDER, EntityType.SNOW_GOLEM);

    /** 高温群系受伤。 */
    private static final List<EntityType<?>> MELTS_IN_HOT_BIOME = List.of(EntityType.SNOW_GOLEM);

    /** 形变后保留飞行能力。 */
    private static final List<EntityType<?>> CAN_FLY = List.of(
            EntityType.ALLAY, EntityType.BAT, EntityType.BEE, EntityType.BLAZE,
            EntityType.ENDER_DRAGON, EntityType.GHAST, EntityType.PARROT,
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

    /** 带 JSON 额外被动说明的内置形变。 */
    private static final List<EntityType<?>> JSON_PASSIVE = List.of(
            EntityType.ARMADILLO, EntityType.AXOLOTL, EntityType.CAMEL, EntityType.CHICKEN);

    /** 带技能的内置形变，按实体类型去重。 */
    private static final List<EntityType<?>> HAS_ABILITY = List.of(
            EntityType.ARMADILLO, EntityType.AXOLOTL, EntityType.BLAZE, EntityType.COW,
            EntityType.CREEPER, EntityType.ENDERMAN, EntityType.ENDERMITE, EntityType.EVOKER,
            EntityType.GHAST, EntityType.LLAMA, EntityType.SNOW_GOLEM, EntityType.TRADER_LLAMA,
            EntityType.WARDEN, EntityType.WITCH);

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

        Set<EntityType<?>> passive = new LinkedHashSet<>();
        passive.addAll(NIGHT_VISION);
        passive.addAll(SLOW_FALLING);
        passive.addAll(AMPHIBIOUS_SPEED);
        passive.addAll(MINING_FATIGUE_IMMUNE);
        passive.addAll(KILL_REGENERATION);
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
    }

    private void addAll(net.minecraft.tags.TagKey<EntityType<?>> key, java.util.Collection<EntityType<?>> types) {
        var appender = tag(key);
        for (EntityType<?> type : types) {
            appender.add(type);
        }
    }
}
