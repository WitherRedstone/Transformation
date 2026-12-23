package com.chinaex123.transformation.api;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.*;

/**
 * 形变定义的注册表访问层。
 * <p>
 * 统一封装形变定义的查询、排序与实体类型索引，客户端与服务端共用。
 */
public final class MorphRegistry {

    /** 形变定义注册表的资源键。 */
    public static final ResourceKey<Registry<MorphDefinition>> KEY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(Transformation.MODID, "morph"));

    private MorphRegistry() {
    }

    /**
     * 获取形变定义的注册表。
     *
     * @param access 注册表访问器
     * @return 形变定义注册表，当前维度没有该注册表时为空
     */
    public static Optional<Registry<MorphDefinition>> registry(RegistryAccess access) {
        return access.registry(KEY);
    }

    /**
     * 按 id 查询形变定义。
     *
     * @param access 注册表访问器
     * @param id     形变 id
     * @return 形变定义，注册表不存在或 id 未注册时为空
     */
    public static Optional<MorphDefinition> get(RegistryAccess access, ResourceLocation id) {
        return registry(access).flatMap(reg -> reg.getOptional(id));
    }

    /**
     * 按 id 查询形变定义，从世界实例取注册表访问器。
     *
     * @param level 世界实例，客户端与服务端均可传
     * @param id    形变 id
     * @return 形变定义，注册表不存在或 id 未注册时为空
     */
    public static Optional<MorphDefinition> get(Level level, ResourceLocation id) {
        return get(level.registryAccess(), id);
    }

    /**
     * 查询某个形变定义对应的注册 id。
     *
     * @param access     注册表访问器
     * @param definition 形变定义
     * @return 注册 id，注册表不存在或定义未注册时为空
     */
    public static Optional<ResourceLocation> idOf(RegistryAccess access, MorphDefinition definition) {
        return registry(access).map(reg -> reg.getKey(definition));
    }

    /**
     * 获取所有形变定义。
     * <p>
     * 按 id 字典序排序，作为界面列表的稳定顺序。
     *
     * @param access 注册表访问器
     * @return 排序后的形变定义列表，注册表不存在时为空列表
     */
    public static List<MorphDefinition> all(RegistryAccess access) {
        return entries(access).stream().map(Map.Entry::getValue).toList();
    }

    /**
     * 获取所有 id 与定义对。
     * <p>
     * 按 id 字典序排序，保证遍历与界面展示顺序稳定。
     *
     * @param access 注册表访问器
     * @return 排序后的 id 与定义对，注册表不存在时为空列表
     */
    public static List<Map.Entry<ResourceLocation, MorphDefinition>> entries(RegistryAccess access) {
        return registry(access).map(reg -> reg.entrySet().stream()
                .map(entry -> Map.entry(entry.getKey().location(), entry.getValue()))
                .sorted(Map.Entry.comparingByKey(Comparator.naturalOrder()))
                .toList()).orElse(List.of());
    }

    /**
     * 建立实体类型到形变 id 的索引。
     * <p>
     * 同一实体类型取 id 字典序最小的定义，引用不存在实体类型的定义跳过并记警告。
     *
     * @param access 注册表访问器
     * @return 实体类型到形变 id 的映射，注册表不存在时为空映射
     */
    public static Map<EntityType<?>, ResourceLocation> indexByEntity(RegistryAccess access) {
        Map<EntityType<?>, ResourceLocation> index = new IdentityHashMap<>();
        for (Map.Entry<ResourceLocation, MorphDefinition> entry : entries(access)) {
            EntityType<?> type = entry.getValue().entityType();
            if (type == null) {
                Transformation.LOGGER.warn("Morph '{}' references unknown entity type '{}', ignored", entry.getKey(), entry.getValue().entity());
                continue;
            }
            index.putIfAbsent(type, entry.getKey());
        }
        return index;
    }

    /**
     * 查询某种实体类型对应的基础形变 id。
     * <p>
     * 优先返回没有配置 variant 的基础定义，否则回退到该类型 id 最小的定义。
     *
     * @param access 注册表访问器
     * @param type   实体类型
     * @return 对应的形变 id，未配置时为空
     */
    public static Optional<ResourceLocation> morphIdForEntity(RegistryAccess access, EntityType<?> type) {
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        ResourceLocation first = null;
        for (Map.Entry<ResourceLocation, MorphDefinition> entry : entries(access)) {
            MorphDefinition definition = entry.getValue();
            if (!definition.entity().equals(typeId)) {
                continue;
            }
            if (!definition.hasVariant()) {
                return Optional.of(entry.getKey());
            }
            if (first == null) {
                first = entry.getKey();
            }
        }
        return Optional.ofNullable(first);
    }

    /**
     * 按实体实际状态查询对应的形变 id。
     * <p>
     * 保存实体 NBT 后挑选条件命中的变体，优先条件键最多者，其次 id 字典序较小者，没有命中时回退基础定义。
     *
     * @param access 注册表访问器
     * @param entity 死亡实体
     * @return 对应的形变 id，该实体类型没有任何定义时为空
     */
    public static Optional<ResourceLocation> morphIdForEntity(RegistryAccess access, LivingEntity entity) {
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        CompoundTag entityTag = entity.saveWithoutId(new CompoundTag());
        ResourceLocation base = null;
        ResourceLocation matched = null;
        int matchedKeys = -1;
        for (Map.Entry<ResourceLocation, MorphDefinition> entry : entries(access)) {
            MorphDefinition definition = entry.getValue();
            if (!definition.entity().equals(typeId)) {
                continue;
            }
            if (!definition.hasVariant()) {
                if (base == null) {
                    base = entry.getKey();
                }
                continue;
            }
            if (!definition.variantMatches(entityTag)) {
                continue;
            }
            int keys = definition.variantKeyCount();
            if (keys > matchedKeys || (keys == matchedKeys && (matched == null || entry.getKey().compareTo(matched) < 0))) {
                matchedKeys = keys;
                matched = entry.getKey();
            }
        }
        return Optional.ofNullable(matched != null ? matched : base);
    }
}
