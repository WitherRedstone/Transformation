package com.chinaex123.transformation.api;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import java.util.*;

/**
 * 形变定义的注册表访问层。
 * <p>
 * 形变定义注册在数据包注册表 transformation:morph 下，JSON 放在
 * data/<命名空间>/transformation/morph/<名称>.json，由原版与 NeoForge 自动同步到客户端。
 */
public final class MorphRegistry {

    /** 注册表键，对应数据包目录 data/<命名空间>/transformation/morph/。 */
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
     * 同一实体类型被多个定义指向时取 id 字典序最小的那个，
     * 引用不存在实体类型的定义会被跳过并打一条警告。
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
     * 查询某种实体对应的形变 id。
     * <p>
     * 按定义里 entity 字段的资源 id 逐一比对，没有定义时返回空。
     *
     * @param access 注册表访问器
     * @param type   实体类型
     * @return 对应的形变 id，未配置时为空
     */
    public static Optional<ResourceLocation> morphIdForEntity(RegistryAccess access, EntityType<?> type) {
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        for (Map.Entry<ResourceLocation, MorphDefinition> entry : entries(access)) {
            if (entry.getValue().entity().equals(typeId)) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }
}
