package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端到客户端的山羊角数量包。
 *
 * @param playerId 目标玩家实体 id
 * @param horns   当前剩余山羊角数量，0~2
 */
public record S2CGoatStatePayload(int playerId, int horns) implements CustomPacketPayload {

    public static final Type<S2CGoatStatePayload> TYPE = new Type<>(Transformation.id("goat_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CGoatStatePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public S2CGoatStatePayload decode(RegistryFriendlyByteBuf buf) {
            return new S2CGoatStatePayload(buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, S2CGoatStatePayload payload) {
            buf.writeVarInt(payload.playerId());
            buf.writeVarInt(payload.horns());
        }
    };

    @Override
    public Type<S2CGoatStatePayload> type() {
        return TYPE;
    }
}
