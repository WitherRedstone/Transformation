package com.chinaex123.transformation.api;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 世界活体生命上限观察缓存。
 * <p>
 * 扫描当前世界已加载活体，记录运行期实际生命上限与变体 NBT，供服务端形变与客户端卡片共用。
 * 按世界、时间与中心位置短时缓存 20 刻，按变体去重，只观察生命上限。
 */
public final class MorphAttributeObservations {

    /** 单次扫描的样本半径，覆盖玩家周围主要活动区域。 */
    private static final double SCAN_RADIUS = 64.0D;

    /** 缓存有效期（刻）。 */
    private static final long CACHE_TICKS = 20L;

    /** 每种实体最多保留的不同变体样本数。 */
    private static final int MAX_SAMPLES_PER_TYPE = 16;

    /** 中心位置移动的失效距离平方，超过则重新扫描。 */
    private static final double CENTER_MOVE_TOLERANCE_SQR = 256.0D;

    /** 一条活体样本：变体 NBT 快照与读取到的属性实际值。 */
    public record Sample(CompoundTag tag, Map<Holder<Attribute>, Double> attributes) {
    }

    /** 当前缓存对应的世界实例。 */
    private static Level cachedLevel;

    /** 当前缓存的扫描时刻，-1 表示尚未缓存。 */
    private static long cachedTick = -1L;

    /** 当前缓存的采样中心位置。 */
    private static Vec3 cachedCenter = Vec3.ZERO;

    /** 实体类型到活体样本列表的缓存。 */
    private static Map<EntityType<?>, List<Sample>> cached = Map.of();

    /** 实体类型到最常见变体 key 的缓存，供众数回退使用。 */
    private static Map<EntityType<?>, String> commonVariants = Map.of();

    private MorphAttributeObservations() {
    }

    /**
     * 取世界活体属性快照，命中短时缓存时直接复用。
     * <p>
     * 客户端与服务端线程可能并发访问，故整段同步。
     *
     * @param level  服务端或客户端世界
     * @param center 采样中心，通常为玩家位置
     * @return 实体类型到活体样本列表的映射
     */
    public static synchronized Map<EntityType<?>, List<Sample>> get(Level level, Vec3 center) {
        long now = level.getGameTime();
        if (level == cachedLevel && cachedTick >= 0L && now - cachedTick >= 0L
                && now - cachedTick < CACHE_TICKS && center.distanceToSqr(cachedCenter) < CENTER_MOVE_TOLERANCE_SQR) {
            return cached;
        }
        ScanResult result = scan(level, center);
        cached = result.samples();
        commonVariants = result.commonVariants();
        cachedLevel = level;
        cachedTick = now;
        cachedCenter = center;
        return cached;
    }

    /**
     * 按实体类型与变体 NBT 从快照中取最贴合的样本。
     * <p>
     * 变体匹配按顶层键忽略大小写比较，命中不了时退回该类型出现次数最多的样本。
     *
     * @param samples 快照
     * @param type    实体类型
     * @param variant 变体 NBT，可为 null
     * @return 匹配到的样本，没有同类型活体时返回 null
     */
    @Nullable
    public static Sample find(Map<EntityType<?>, List<Sample>> samples, EntityType<?> type,
                              @Nullable CompoundTag variant) {
        List<Sample> list = samples.get(type);
        if (list == null || list.isEmpty()) {
            return null;
        }
        Sample common = pickCommon(list, commonVariants.get(type));
        if (variant == null || variant.isEmpty()) {
            return common;
        }
        for (Sample sample : list) {
            if (variantMatches(variant, sample.tag())) {
                return sample;
            }
        }
        return common;
    }

    /** 清空观察缓存，切换世界或维度时调用。 */
    public static synchronized void clear() {
        cached = Map.of();
        commonVariants = Map.of();
        cachedLevel = null;
        cachedTick = -1L;
        cachedCenter = Vec3.ZERO;
    }

    /** 扫描结果：按变体去重的样本表与每类型最常见变体 key。 */
    private record ScanResult(Map<EntityType<?>, List<Sample>> samples,
                              Map<EntityType<?>, String> commonVariants) {
    }

    /**
     * 扫描玩家周围已加载活体，按变体去重建立索引。
     * <p>
     * 每种类型最多保留 16 个不同变体，同变体仍累加计数以保证众数判断不受上限影响。
     *
     * @param level  服务端或客户端世界
     * @param center 采样中心
     * @return 按变体去重的样本表与每类型最常见变体 key
     */
    private static ScanResult scan(Level level, Vec3 center) {
        Map<EntityType<?>, Map<String, Sample>> grouped = new HashMap<>();
        Map<EntityType<?>, Map<String, Integer>> counts = new HashMap<>();
        double r = SCAN_RADIUS;
        AABB box = new AABB(center.x - r, center.y - r, center.z - r,
                center.x + r, center.y + r, center.z + r);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!living.isAlive()) {
                continue;
            }
            EntityType<?> type = living.getType();
            Map<Holder<Attribute>, Double> values = MorphAttributes.readObservedAttributes(living);
            if (values.isEmpty()) {
                continue;
            }
            CompoundTag tag;
            try {
                tag = living.saveWithoutId(new CompoundTag());
            } catch (Exception e) {
                Transformation.LOGGER.warn("Unable to snapshot variant NBT for attribute observation of {}", type, e);
                tag = new CompoundTag();
            }
            String variantKey = tag.toString();
            Map<String, Sample> byVariant = grouped.computeIfAbsent(type, key -> new HashMap<>());
            Map<String, Integer> typeCounts = counts.computeIfAbsent(type, key -> new HashMap<>());
            typeCounts.merge(variantKey, 1, Integer::sum);
            if (!byVariant.containsKey(variantKey) && byVariant.size() >= MAX_SAMPLES_PER_TYPE) {
                continue;
            }
            byVariant.putIfAbsent(variantKey, new Sample(tag, values));
        }
        Map<EntityType<?>, List<Sample>> samples = new HashMap<>();
        Map<EntityType<?>, String> common = new HashMap<>();
        for (Map.Entry<EntityType<?>, Map<String, Sample>> entry : grouped.entrySet()) {
            samples.put(entry.getKey(), List.copyOf(entry.getValue().values()));
            Map<String, Integer> typeCounts = counts.get(entry.getKey());
            if (typeCounts != null && !typeCounts.isEmpty()) {
                common.put(entry.getKey(), typeCounts.entrySet().stream()
                        .max(Comparator.comparingInt(Map.Entry::getValue))
                        .map(Map.Entry::getKey).orElse(null));
            }
        }
        return new ScanResult(Map.copyOf(samples), Map.copyOf(common));
    }

    /** 取该类型出现次数最多的变体样本，找不到时退回第一个。 */
    @Nullable
    private static Sample pickCommon(List<Sample> list, @Nullable String variantKey) {
        if (variantKey != null) {
            for (Sample sample : list) {
                if (variantKey.equals(sample.tag().toString())) {
                    return sample;
                }
            }
        }
        return list.get(0);
    }

    /** 检查变体 NBT 的顶层键是否与活体 NBT 一致，键名忽略大小写。 */
    private static boolean variantMatches(CompoundTag variant, CompoundTag sampleTag) {
        for (String key : variant.getAllKeys()) {
            Tag expected = variant.get(key);
            if (expected == null) {
                continue;
            }
            Tag actual = findIgnoreCase(sampleTag, key);
            if (actual == null || !actual.equals(expected)) {
                return false;
            }
        }
        return true;
    }

    /** 在 NBT 中忽略大小写查找顶层键。 */
    @Nullable
    private static Tag findIgnoreCase(CompoundTag tag, String key) {
        Tag direct = tag.get(key);
        if (direct != null) {
            return direct;
        }
        for (String candidate : tag.getAllKeys()) {
            if (candidate.equalsIgnoreCase(key)) {
                return tag.get(candidate);
            }
        }
        return null;
    }
}
