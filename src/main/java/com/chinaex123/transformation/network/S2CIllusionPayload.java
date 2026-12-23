package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端到客户端的幻术师分身状态包。
 * <p>
 * durationTicks 为 0 时表示立即结束分身显示。
 *
 * @param playerId      释放技能的玩家实体 id
 * @param count         分身数量
 * @param durationTicks 分身持续刻数
 */
public record S2CIllusionPayload(int playerId, int count, int durationTicks) implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 illusion_clones。 */
    public static final Type<S2CIllusionPayload> TYPE = new Type<>(Transformation.id("illusion_clones"));

    /** 网络流编解码器，依次读写玩家 id、分身数量与持续刻数。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CIllusionPayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取分身状态包。
         *
         * @param buf 网络缓冲区
         * @return 解码出的分身状态包
         */
        @Override
        public S2CIllusionPayload decode(RegistryFriendlyByteBuf buf) {
            return new S2CIllusionPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        /**
         * 把分身状态包写入网络缓冲区。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的分身状态包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, S2CIllusionPayload payload) {
            buf.writeVarInt(payload.playerId());
            buf.writeVarInt(payload.count());
            buf.writeVarInt(payload.durationTicks());
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<S2CIllusionPayload> type() {
        return TYPE;
    }
}
