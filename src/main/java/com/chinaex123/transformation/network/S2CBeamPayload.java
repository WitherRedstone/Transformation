package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端到客户端的远古守卫者激光开始包。
 *
 * @param playerId      释放技能的玩家实体 id
 * @param targetId      被锁定的目标实体 id
 * @param durationTicks 激光持续刻数
 */
public record S2CBeamPayload(int playerId, int targetId, int durationTicks) implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 elder_beam_start。 */
    public static final Type<S2CBeamPayload> TYPE = new Type<>(Transformation.id("elder_beam_start"));

    /** 网络流编解码器，依次读写玩家 id、目标 id 与持续刻数。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CBeamPayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取激光开始包。
         *
         * @param buf 网络缓冲区
         * @return 解码出的激光开始包
         */
        @Override
        public S2CBeamPayload decode(RegistryFriendlyByteBuf buf) {
            return new S2CBeamPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        /**
         * 把激光开始包写入网络缓冲区。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的激光开始包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, S2CBeamPayload payload) {
            buf.writeVarInt(payload.playerId());
            buf.writeVarInt(payload.targetId());
            buf.writeVarInt(payload.durationTicks());
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<S2CBeamPayload> type() {
        return TYPE;
    }
}
