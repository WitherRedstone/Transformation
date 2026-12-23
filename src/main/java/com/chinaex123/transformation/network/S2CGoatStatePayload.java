package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端到客户端的山羊角数量包。
 *
 * @param playerId 目标玩家实体 id
 * @param horns    当前剩余山羊角数量，0~2
 */
public record S2CGoatStatePayload(int playerId, int horns) implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 goat_state。 */
    public static final Type<S2CGoatStatePayload> TYPE = new Type<>(Transformation.id("goat_state"));

    /** 网络流编解码器，依次读写玩家 id 与剩余角数。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CGoatStatePayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取山羊角数量包。
         *
         * @param buf 网络缓冲区
         * @return 解码出的山羊角数量包
         */
        @Override
        public S2CGoatStatePayload decode(RegistryFriendlyByteBuf buf) {
            return new S2CGoatStatePayload(buf.readVarInt(), buf.readVarInt());
        }

        /**
         * 把山羊角数量包写入网络缓冲区。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的山羊角数量包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, S2CGoatStatePayload payload) {
            buf.writeVarInt(payload.playerId());
            buf.writeVarInt(payload.horns());
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<S2CGoatStatePayload> type() {
        return TYPE;
    }
}
