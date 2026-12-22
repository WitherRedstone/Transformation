package com.chinaex123.transformation.client;

import com.chinaex123.transformation.api.ability.MorphAbilities;
import com.chinaex123.transformation.client.render.SoulGhostManager;
import com.chinaex123.transformation.network.S2CGoatStatePayload;
import com.chinaex123.transformation.network.S2CSniffPayload;
import com.chinaex123.transformation.network.S2CSoulAbsorbPayload;
import net.minecraft.client.Minecraft;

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
     * 取嗅探动画已进行的刻数，未开始返回 -1。
     *
     * @param playerId      玩家实体 id
     * @param currentTick   当前客户端 tickCount
     * @return 已进行刻数，未开始返回 -1
     */
    public static long sniffElapsed(int playerId, long currentTick) {
        Long start = SNIFF_STARTS.get(playerId);
        return start == null ? -1L : currentTick - start;
    }

    /** 清理指定玩家的嗅探动画状态。 */
    public static void clearSniff(int playerId) {
        SNIFF_STARTS.remove(playerId);
    }
}
