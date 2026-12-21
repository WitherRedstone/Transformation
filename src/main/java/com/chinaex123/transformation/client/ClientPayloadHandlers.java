package com.chinaex123.transformation.client;

import com.chinaex123.transformation.client.render.SoulGhostManager;
import com.chinaex123.transformation.network.S2CSoulAbsorbPayload;

/**
 * 客户端网络包处理桥接。
 * <p>
 * 由 MorphNetwork 在客户端线程调用，只负责把数据包字段转交给对应的客户端逻辑。
 */
public final class ClientPayloadHandlers {

    /**
     * 处理服务端下发的魂魄吸收特效包。
     *
     * @param payload 包含生物类型、死亡位置与目标玩家 id 的数据包
     */
    public static void handleSoulAbsorb(S2CSoulAbsorbPayload payload) {
        SoulGhostManager.add(payload.entityTypeId(), payload.x(), payload.y(), payload.z(), payload.targetPlayerId());
    }
}
