package com.chinaex123.transformation.client;

import com.chinaex123.transformation.client.render.SoulGhostManager;
import com.chinaex123.transformation.network.S2CGoatStatePayload;
import com.chinaex123.transformation.network.S2CSoulAbsorbPayload;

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
}
