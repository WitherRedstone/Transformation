package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端到客户端的嗅探动画开始包。
 *
 * @param playerId 目标玩家实体 id
 */
public record S2CSniffPayload(int playerId) implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 sniff_start。 */
    public static final Type<S2CSniffPayload> TYPE = new Type<>(Transformation.id("sniff_start"));

    /** 网络流编解码器，只传输玩家 id 一个字段。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CSniffPayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取嗅探动画开始包。
         *
         * @param buf 网络缓冲区
         * @return 解码出的嗅探动画开始包
         */
        @Override
        public S2CSniffPayload decode(RegistryFriendlyByteBuf buf) {
            return new S2CSniffPayload(buf.readVarInt());
        }

        /**
         * 把嗅探动画开始包写入网络缓冲区。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的嗅探动画开始包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, S2CSniffPayload payload) {
            buf.writeVarInt(payload.playerId());
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<S2CSniffPayload> type() {
        return TYPE;
    }
}
