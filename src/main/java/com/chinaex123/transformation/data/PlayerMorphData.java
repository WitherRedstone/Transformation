package com.chinaex123.transformation.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * 挂在玩家身上的形变进度数据。
 * <p>
 * unlocked 保存已收录的形变 id，favorites 保存收藏的形变 id，
 * killCounts 保存每个形变对应生物的击杀计数，
 * currentMorph 保存当前正在使用的形变 id，为 null 表示人类形态。
 * 通过 MorphApi 读写，修改后必须触发同步。
 */
public final class PlayerMorphData {

    /** 已收录的形变 id，用 LinkedHashSet 保持收录顺序。 */
    private final Set<ResourceLocation> unlocked = new LinkedHashSet<>();

    /** 已收藏的形变 id。 */
    private final Set<ResourceLocation> favorites = new LinkedHashSet<>();

    /** 形变 id 到对应生物击杀次数的映射。 */
    private final Map<ResourceLocation, Integer> killCounts = new LinkedHashMap<>();

    /** 当前形变 id，null 表示人类形态。 */
    @Nullable
    private ResourceLocation currentMorph;

    /** 技能下一次可用时间，单位为游戏刻；仅服务端运行期使用，不存档也不同步。 */
    private long abilityReadyAt;

    /** 形变敌意结束时间，单位为游戏刻；玩家攻击生物后同类生物会重新主动攻击，不存档也不同步。 */
    private long hostilityUntil;

    /** 形变环境音累积触发值，仅服务端运行期使用。 */
    private int ambientSoundChance;

    public PlayerMorphData() {
    }

    /**
     * 按存档或网络数据创建进度数据。
     *
     * @param unlocked    已收录的形变 id 列表
     * @param favorites   已收藏的形变 id 列表
     * @param currentMorph 当前形变 id，为空表示人类形态
     */
    public PlayerMorphData(List<ResourceLocation> unlocked, List<ResourceLocation> favorites, Optional<ResourceLocation> currentMorph) {
        this(unlocked, favorites, currentMorph, Map.of());
    }

    /**
     * 按存档或网络数据创建进度数据，包含击杀计数。
     *
     * @param unlocked     已收录的形变 id 列表
     * @param favorites    已收藏的形变 id 列表
     * @param currentMorph 当前形变 id，为空表示人类形态
     * @param killCounts   形变 id 到击杀次数的映射
     */
    public PlayerMorphData(List<ResourceLocation> unlocked, List<ResourceLocation> favorites,
                           Optional<ResourceLocation> currentMorph, Map<ResourceLocation, Integer> killCounts) {
        this.unlocked.addAll(unlocked);
        this.favorites.addAll(favorites);
        this.currentMorph = currentMorph.orElse(null);
        this.killCounts.putAll(killCounts);
    }

    /**
     * 获取已收录的形变 id。
     *
     * @return 不可修改的收录集合
     */
    public Set<ResourceLocation> unlocked() {
        return Collections.unmodifiableSet(this.unlocked);
    }

    /**
     * 获取已收藏的形变 id。
     *
     * @return 不可修改的收藏集合
     */
    public Set<ResourceLocation> favorites() {
        return Collections.unmodifiableSet(this.favorites);
    }

    /**
     * 获取当前的形变 id。
     *
     * @return 当前形变 id，人类形态时为空
     */
    public Optional<ResourceLocation> currentMorph() {
        return Optional.ofNullable(this.currentMorph);
    }

    /**
     * 获取指定形变的击杀计数。
     *
     * @param morphId 形变 id
     * @return 击杀次数，从未击杀过返回 0
     */
    public int killCount(ResourceLocation morphId) {
        return this.killCounts.getOrDefault(morphId, 0);
    }

    /**
     * 给指定形变的击杀计数加一。
     *
     * @param morphId 形变 id
     * @return 增加后的击杀次数
     */
    public int incrementKill(ResourceLocation morphId) {
        int next = this.killCount(morphId) + 1;
        this.killCounts.put(morphId, next);
        return next;
    }

    /**
     * 获取全部击杀计数。
     *
     * @return 不可修改的形变 id 到击杀次数的映射
     */
    public Map<ResourceLocation, Integer> killCounts() {
        return Collections.unmodifiableMap(this.killCounts);
    }

    /**
     * 判断玩家是否已收录指定形变。
     *
     * @param morphId 形变 id
     * @return 已收录返回 true，否则返回 false
     */
    public boolean isUnlocked(ResourceLocation morphId) {
        return this.unlocked.contains(morphId);
    }

    /**
     * 判断玩家是否收藏了指定形变。
     *
     * @param morphId 形变 id
     * @return 已收藏返回 true，否则返回 false
     */
    public boolean isFavorite(ResourceLocation morphId) {
        return this.favorites.contains(morphId);
    }

    /**
     * 收录一个形变。
     *
     * @param morphId 形变 id
     * @return 本次是新收录返回 true，之前已收录返回 false
     */
    public boolean unlock(ResourceLocation morphId) {
        return this.unlocked.add(morphId);
    }

    /**
     * 设置收藏状态。
     * <p>
     * 是否允许收藏由 MorphApi 负责校验，这里只做集合的增删。
     *
     * @param morphId  形变 id
     * @param favorite 是否收藏
     * @return 本次操作改变了收藏状态返回 true，否则返回 false
     */
    public boolean setFavorite(ResourceLocation morphId, boolean favorite) {
        if (favorite) {
            return this.favorites.add(morphId);
        }
        return this.favorites.remove(morphId);
    }

    /**
     * 设置当前形变。
     *
     * @param morphId 形变 id，null 表示恢复人类形态
     */
    public void setCurrentMorph(@Nullable ResourceLocation morphId) {
        this.currentMorph = morphId;
    }

    /**
     * 获取技能下一次可用的游戏刻。
     *
     * @return 技能可用时间，单位为游戏刻
     */
    public long abilityReadyAt() {
        return this.abilityReadyAt;
    }

    /**
     * 设置技能下一次可用的游戏刻。
     *
     * @param gameTime 技能可用时间，单位为游戏刻
     */
    public void setAbilityReadyAt(long gameTime) {
        this.abilityReadyAt = gameTime;
    }

    /**
     * 获取形变敌意结束的游戏刻。
     *
     * @return 敌意结束时间，单位为游戏刻
     */
    public long hostilityUntil() {
        return this.hostilityUntil;
    }

    /**
     * 设置形变敌意结束的游戏刻。
     *
     * @param gameTime 敌意结束时间，单位为游戏刻
     */
    public void setHostilityUntil(long gameTime) {
        this.hostilityUntil = gameTime;
    }

    /**
     * 获取环境音累积触发值。
     *
     * @return 当前累积值
     */
    public int ambientSoundChance() {
        return this.ambientSoundChance;
    }

    /**
     * 设置环境音累积触发值。
     *
     * @param chance 新的累积值
     */
    public void setAmbientSoundChance(int chance) {
        this.ambientSoundChance = chance;
    }

    /** 用于存档与数据包读写的编解码器，各字段均有缺省值，老存档缺少击杀计数时读为空映射。 */
    public static final Codec<PlayerMorphData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("unlocked", List.of()).forGetter(data -> List.copyOf(data.unlocked)),
            ResourceLocation.CODEC.listOf().optionalFieldOf("favorites", List.of()).forGetter(data -> List.copyOf(data.favorites)),
            ResourceLocation.CODEC.optionalFieldOf("current").forGetter(data -> Optional.ofNullable(data.currentMorph)),
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.intRange(0, Integer.MAX_VALUE))
                    .optionalFieldOf("kill_counts", Map.of()).forGetter(data -> Map.copyOf(data.killCounts))
    ).apply(instance, PlayerMorphData::new));

    /** 服务端与客户端之间的网络同步编解码器，依次写入收录、收藏与当前形态。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerMorphData> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取进度数据。
         *
         * @param buf 网络缓冲区
         * @return 解码出的进度数据
         */
        @Override
        public PlayerMorphData decode(RegistryFriendlyByteBuf buf) {
            int unlockedSize = buf.readVarInt();
            List<ResourceLocation> unlocked = new ArrayList<>(unlockedSize);
            for (int i = 0; i < unlockedSize; i++) {
                unlocked.add(buf.readResourceLocation());
            }
            int favoriteSize = buf.readVarInt();
            List<ResourceLocation> favorites = new ArrayList<>(favoriteSize);
            for (int i = 0; i < favoriteSize; i++) {
                favorites.add(buf.readResourceLocation());
            }
            ResourceLocation current = buf.readBoolean() ? buf.readResourceLocation() : null;
            int killSize = buf.readVarInt();
            Map<ResourceLocation, Integer> killCounts = new LinkedHashMap<>();
            for (int i = 0; i < killSize; i++) {
                killCounts.put(buf.readResourceLocation(), buf.readVarInt());
            }
            return new PlayerMorphData(unlocked, favorites, Optional.ofNullable(current), killCounts);
        }

        /**
         * 把进度数据写入网络缓冲区。
         *
         * @param buf  网络缓冲区
         * @param data 待编码的进度数据
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, PlayerMorphData data) {
            buf.writeVarInt(data.unlocked.size());
            for (ResourceLocation id : data.unlocked) {
                buf.writeResourceLocation(id);
            }
            buf.writeVarInt(data.favorites.size());
            for (ResourceLocation id : data.favorites) {
                buf.writeResourceLocation(id);
            }
            if (data.currentMorph != null) {
                buf.writeBoolean(true);
                buf.writeResourceLocation(data.currentMorph);
            } else {
                buf.writeBoolean(false);
            }
            buf.writeVarInt(data.killCounts.size());
            for (Map.Entry<ResourceLocation, Integer> entry : data.killCounts.entrySet()) {
                buf.writeResourceLocation(entry.getKey());
                buf.writeVarInt(entry.getValue());
            }
        }
    };
}
