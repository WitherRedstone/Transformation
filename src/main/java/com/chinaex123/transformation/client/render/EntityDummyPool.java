package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.MorphAttributeObservations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * 客户端预览实体工具。
 * <p>
 * get 按实体类型与变体缓存共享假实体，供界面卡片预览与分类探测使用；
 * create 每次新建独立假实体，供形态渲染与魂魄特效使用。
 * 假实体只存在于客户端内存，不加入世界，切换世界时清空缓存。
 */
public final class EntityDummyPool {

    /**
     * 预览缓存的键。
     *
     * @param type    实体类型
     * @param variant 变体 NBT 副本，基础形态为 null
     */
    private record DummyKey(EntityType<?> type, @Nullable CompoundTag variant) {
    }

    /** 实体类型与变体到共享预览实体的缓存。 */
    private static final Map<DummyKey, LivingEntity> CACHE = new HashMap<>();

    /** 缓存对应的世界实例，引用变化说明切换了世界或维度。 */
    private static Level cachedLevel;

    /** 禁止实例化。 */
    private EntityDummyPool() {
    }

    /**
     * 获取或创建基础形态的共享预览假实体。
     *
     * @param type  要预览的实体类型
     * @param level 用于创建实体的客户端世界
     * @return 共享的预览实体，创建失败返回 null
     */
    @Nullable
    public static LivingEntity get(EntityType<?> type, Level level) {
        return get(type, null, level);
    }

    /**
     * 获取或创建带变体的共享预览假实体。
     * <p>
     * 世界实例变化时先清空缓存；新建假实体套用变体 NBT 并按站在地上处理，以播放陆地待机姿态。
     *
     * @param type    要预览的实体类型
     * @param variant 变体 NBT，基础形态传 null
     * @param level   用于创建实体的客户端世界
     * @return 共享的预览实体，创建失败返回 null
     */
    @Nullable
    public static LivingEntity get(EntityType<?> type, @Nullable CompoundTag variant, Level level) {
        if (cachedLevel != level) {
            CACHE.clear();
            cachedLevel = level;
        }
        DummyKey key = new DummyKey(type, variant == null ? null : variant.copy());
        if (CACHE.containsKey(key)) {
            return CACHE.get(key);
        }
        LivingEntity created = create(type, variant, level);
        if (created != null) {
            created.setOnGround(true);
            created.setDeltaMovement(0.0D, 0.0D, 0.0D);
        }
        CACHE.put(key, created);
        return created;
    }

    /**
     * 新建一个基础形态的独立假实体。
     *
     * @param type  要创建的实体类型
     * @param level 用于创建实体的世界
     * @return 新建的假实体，失败返回 null
     */
    @Nullable
    public static LivingEntity create(EntityType<?> type, Level level) {
        return create(type, null, level);
    }

    /**
     * 新建一个带变体的独立假实体。
     * <p>
     * 创建失败或非生物类型记日志并返回 null；变体 NBT 套用失败时保留基础形态并记警告。
     *
     * @param type    要创建的实体类型
     * @param variant 变体 NBT，基础形态传 null
     * @param level   用于创建实体的世界
     * @return 新建的假实体，失败返回 null
     */
    @Nullable
    public static LivingEntity create(EntityType<?> type, @Nullable CompoundTag variant, Level level) {
        try {
            Entity entity = type == EntityType.ALLAY ? new AllayMorphDummy(level) : type.create(level);
            if (entity instanceof LivingEntity living) {
                if (variant != null && !variant.isEmpty()) {
                    try {
                        living.load(variant.copy());
                    } catch (Exception e) {
                        Transformation.LOGGER.warn("Unable to apply variant {} to dummy entity {}", variant, type);
                    }
                }
                return living;
            }
        } catch (Exception e) {
            Transformation.LOGGER.warn("Unable to create dummy entity for {}", type);
        }
        return null;
    }

    /**
     * 清空共享预览实体缓存。
     * <p>
     * 切换世界、维度或卸载客户端资源时调用，下次 get 会重新创建。
     */
    public static void clear() {
        CACHE.clear();
        cachedLevel = null;
        MorphAttributeObservations.clear();
    }
}
