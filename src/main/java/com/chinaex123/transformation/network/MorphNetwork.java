package com.chinaex123.transformation.network;

import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.client.ClientPayloadHandlers;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 模组网络包注册与处理入口。
 * <p>
 * 注册形变请求、收藏切换与飘魂特效三种包，并分发到服务端或客户端处理。
 */
public final class MorphNetwork {

    /**
     * 注册模组的所有自定义网络包。
     * <p>
     * 形变请求与收藏切换是客户端到服务端，飘魂特效是服务端到客户端，
     *
     * @param event 网络包注册事件
     */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(C2STransformPayload.TYPE, C2STransformPayload.STREAM_CODEC, MorphNetwork::handleTransform);
        registrar.playToServer(C2SFavoritePayload.TYPE, C2SFavoritePayload.STREAM_CODEC, MorphNetwork::handleFavorite);
        registrar.playToServer(C2SAbilityPayload.TYPE, C2SAbilityPayload.STREAM_CODEC, MorphNetwork::handleAbility);
        registrar.playToClient(S2CSoulAbsorbPayload.TYPE, S2CSoulAbsorbPayload.STREAM_CODEC, MorphNetwork::handleSoulAbsorb);
        registrar.playToClient(S2CGoatStatePayload.TYPE, S2CGoatStatePayload.STREAM_CODEC, MorphNetwork::handleGoatState);
        registrar.playToClient(S2CSniffPayload.TYPE, S2CSniffPayload.STREAM_CODEC, MorphNetwork::handleSniff);
    }

    /**
     * 客户端处理嗅探动画开始包。
     *
     * @param payload 嗅探动画包
     * @param context 网络包上下文
     */
    private static void handleSniff(S2CSniffPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientPayloadHandlers.handleSniff(payload));
    }

    /**
     * 服务端处理技能释放请求包。
     *
     * @param payload 技能释放请求包
     * @param context 网络包上下文，提供接收方玩家
     */
    private static void handleAbility(C2SAbilityPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                MorphApi.useAbility(player);
            }
        });
    }

    /**
     * 服务端处理形变请求包。
     *
     * @param payload 形变请求包
     * @param context 网络包上下文，提供接收方玩家
     */
    private static void handleTransform(C2STransformPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                MorphApi.transform(player, payload.morphId());
            }
        });
    }

    /**
     * 服务端处理收藏切换包。
     *
     * @param payload 收藏切换包
     * @param context 网络包上下文，提供接收方玩家
     */
    private static void handleFavorite(C2SFavoritePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                MorphApi.toggleFavorite(player, payload.morphId());
            }
        });
    }

    /**
     * 客户端处理飘魂特效包。
     *
     * @param payload 飘魂特效包
     * @param context 网络包上下文，用于把处理排入客户端队列
     */
    private static void handleSoulAbsorb(S2CSoulAbsorbPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientPayloadHandlers.handleSoulAbsorb(payload));
    }

    /**
     * 客户端处理山羊角数量同步包。
     *
     * @param payload 山羊角数量包
     * @param context 网络包上下文
     */
    private static void handleGoatState(S2CGoatStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientPayloadHandlers.handleGoatState(payload));
    }
}
