package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端到客户端的飘魂特效包。
 * <p>
 * 在指定位置播放生物化作半透明魂魄飘向目标玩家的视觉效果。
 *
 * @param entityTypeId   魂魄显示为哪种生物，实体类型注册名
 * @param x              死亡位置 X 坐标
 * @param y              死亡位置 Y 坐标
 * @param z              死亡位置 Z 坐标
 * @param targetPlayerId 目标玩家，即击杀者的实体 id
 */
public record S2CSoulAbsorbPayload(ResourceLocation entityTypeId, double x, double y, double z, int targetPlayerId) implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 soul_absorb。 */
    public static final Type<S2CSoulAbsorbPayload> TYPE = new Type<>(Transformation.id("soul_absorb"));

    /** 网络流编解码器，依次传输生物类型、死亡位置与目标玩家 id。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, S2CSoulAbsorbPayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取网络包。
         *
         * @param buf 网络缓冲区
         * @return 解码出的飘魂特效包
         */
        @Override
        public S2CSoulAbsorbPayload decode(RegistryFriendlyByteBuf buf) {
            return new S2CSoulAbsorbPayload(buf.readResourceLocation(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt());
        }

        /**
         * 把网络包写入网络缓冲区。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的飘魂特效包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, S2CSoulAbsorbPayload payload) {
            buf.writeResourceLocation(payload.entityTypeId());
            buf.writeDouble(payload.x());
            buf.writeDouble(payload.y());
            buf.writeDouble(payload.z());
            buf.writeVarInt(payload.targetPlayerId());
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<S2CSoulAbsorbPayload> type() {
        return TYPE;
    }
}
