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

    public static final Type<S2CSniffPayload> TYPE = new Type<>(Transformation.id("sniff_start"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CSniffPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public S2CSniffPayload decode(RegistryFriendlyByteBuf buf) {
            return new S2CSniffPayload(buf.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, S2CSniffPayload payload) {
            buf.writeVarInt(payload.playerId());
        }
    };

    @Override
    public Type<S2CSniffPayload> type() {
        return TYPE;
    }
}
