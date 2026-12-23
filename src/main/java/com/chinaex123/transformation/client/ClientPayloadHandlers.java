package com.chinaex123.transformation.client;

import com.chinaex123.transformation.api.ability.MorphAbilities;
import com.chinaex123.transformation.client.render.SoulGhostManager;
import com.chinaex123.transformation.network.*;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端网络包处理桥接。
 * <p>
 * 由 MorphNetwork 在客户端线程调用，只负责把数据包字段转交给对应的客户端逻辑。
 */
public final class ClientPayloadHandlers {

    /** 玩家实体 id 到当前山羊角数量的映射，未收到同步包时按双角处理。 */
    private static final Map<Integer, Integer> GOAT_HORNS = new ConcurrentHashMap<>();

    /** 玩家实体 id 到嗅探动画开始时的客户端 tickCount 映射。 */
    private static final Map<Integer, Long> SNIFF_STARTS = new ConcurrentHashMap<>();

    /** 玩家实体 id 到远古守卫者激光状态的映射。 */
    private static final Map<Integer, BeamState> BEAMS = new ConcurrentHashMap<>();

    /** 玩家实体 id 到幻术师分身状态的映射。 */
    private static final Map<Integer, IllusionState> ILLUSIONS = new ConcurrentHashMap<>();

    /** 客户端激光状态：开始刻、持续刻数、目标实体 id。 */
    public record BeamState(long startTick, int durationTicks, int targetId) {
    }

    /** 客户端幻术师分身状态：开始刻、持续刻数、分身数量。 */
    public record IllusionState(long startTick, int durationTicks, int count) {
    }

    /**
     * 处理服务端下发的魂魄吸收特效包。
     *
     * @param payload 包含生物类型、死亡位置与目标玩家 id 的数据包
     */
    public static void handleSoulAbsorb(S2CSoulAbsorbPayload payload) {
        SoulGhostManager.add(payload.entityTypeId(), payload.x(), payload.y(), payload.z(), payload.targetPlayerId());
    }

    /**
     * 记录服务端下发的山羊角数量，供假实体渲染读取。
     *
     * @param payload 包含玩家实体 id 与剩余角数的数据包
     */
    public static void handleGoatState(S2CGoatStatePayload payload) {
        GOAT_HORNS.put(payload.playerId(), payload.horns());
    }

    /**
     * 取指定玩家当前应显示的山羊角数量。
     *
     * @param playerId 玩家实体 id
     * @return 剩余角数，未同步过时按双角返回
     */
    public static int goatHorns(int playerId) {
        return GOAT_HORNS.getOrDefault(playerId, 2);
    }

    /**
     * 记录嗅探动画开始，以本地玩家 tickCount 作为时间基准。
     *
     * @param payload 包含玩家实体 id 的数据包
     */
    public static void handleSniff(S2CSniffPayload payload) {
        var player = Minecraft.getInstance().player;
        long tick = player == null ? 0L : player.tickCount;
        SNIFF_STARTS.put(payload.playerId(), tick);
        MorphAbilities.markClientSniff(payload.playerId(), tick);
    }

    /**
     * 取嗅探动画已进行的刻数。
     *
     * @param playerId    玩家实体 id
     * @param currentTick 当前客户端 tickCount
     * @return 已进行刻数，未开始返回 -1
     */
    public static long sniffElapsed(int playerId, long currentTick) {
        Long start = SNIFF_STARTS.get(playerId);
        return start == null ? -1L : currentTick - start;
    }

    /**
     * 清理指定玩家的嗅探动画状态。
     *
     * @param playerId 玩家实体 id
     */
    public static void clearSniff(int playerId) {
        SNIFF_STARTS.remove(playerId);
    }

    /**
     * 记录服务端下发的远古守卫者激光状态，durationTicks 为 0 时立即结束。
     *
     * @param payload 包含玩家实体 id、持续刻数与目标实体 id 的数据包
     */
    public static void handleBeam(S2CBeamPayload payload) {
        if (payload.durationTicks() <= 0) {
            BEAMS.remove(payload.playerId());
            return;
        }
        var player = Minecraft.getInstance().player;
        long tick = player == null ? 0L : player.tickCount;
        BEAMS.put(payload.playerId(), new BeamState(tick, payload.durationTicks(), payload.targetId()));
    }

    /**
     * 取指定玩家的激光状态，已结束返回 null 并清理。
     *
     * @param playerId    玩家实体 id
     * @param currentTick 当前客户端 tickCount
     * @return 当前激光状态，已结束返回 null
     */
    public static BeamState beamState(int playerId, long currentTick) {
        BeamState state = BEAMS.get(playerId);
        if (state == null) {
            return null;
        }
        if (currentTick - state.startTick() >= state.durationTicks()) {
            BEAMS.remove(playerId);
            return null;
        }
        return state;
    }

    /**
     * 清理指定玩家的激光状态。
     *
     * @param playerId 玩家实体 id
     */
    public static void clearBeam(int playerId) {
        BEAMS.remove(playerId);
    }

    /**
     * 取所有仍在持续时间内的激光状态快照，超时条目顺带清理。
     *
     * @param currentTick 当前客户端 tickCount
     * @return 激光状态快照
     */
    public static Map<Integer, BeamState> activeBeams(long currentTick) {
        BEAMS.entrySet().removeIf(entry ->
                currentTick - entry.getValue().startTick() >= entry.getValue().durationTicks());
        return Map.copyOf(BEAMS);
    }

    /**
     * 记录服务端下发的幻术师分身状态，durationTicks 为 0 时立即结束。
     *
     * @param payload 包含玩家实体 id、持续刻数与分身数量的数据包
     */
    public static void handleIllusion(S2CIllusionPayload payload) {
        var player = Minecraft.getInstance().player;
        long tick = player == null ? 0L : player.tickCount;
        if (payload.durationTicks() <= 0) {
            ILLUSIONS.remove(payload.playerId());
        } else {
            ILLUSIONS.put(payload.playerId(),
                    new IllusionState(tick, payload.durationTicks(), payload.count()));
        }
    }

    /**
     * 取指定玩家仍在持续时间内的幻术师分身状态，超时返回 null 并清理。
     *
     * @param playerId    玩家实体 id
     * @param currentTick 当前客户端 tickCount
     * @return 分身状态，超时返回 null
     */
    @Nullable
    public static IllusionState illusionState(int playerId, long currentTick) {
        IllusionState state = ILLUSIONS.get(playerId);
        if (state == null) {
            return null;
        }
        if (currentTick - state.startTick() >= state.durationTicks()) {
            ILLUSIONS.remove(playerId);
            return null;
        }
        return state;
    }

    /**
     * 取所有仍在持续时间内的幻术师分身状态快照，超时条目顺带清理。
     *
     * @param currentTick 当前客户端 tickCount
     * @return 分身状态快照
     */
    public static Map<Integer, IllusionState> activeIllusions(long currentTick) {
        ILLUSIONS.entrySet().removeIf(entry ->
                currentTick - entry.getValue().startTick() >= entry.getValue().durationTicks());
        return Map.copyOf(ILLUSIONS);
    }

    /**
     * 清理指定玩家的幻术师分身状态。
     *
     * @param playerId 玩家实体 id
     */
    public static void clearIllusion(int playerId) {
        ILLUSIONS.remove(playerId);
    }

    /**
     * 切换世界或断线时清空所有激光、分身与嗅探状态，避免旧世界的实体 id 被误用。
     */
    public static void clearCombatVisuals() {
        BEAMS.clear();
        ILLUSIONS.clear();
        SNIFF_STARTS.clear();
    }
}
