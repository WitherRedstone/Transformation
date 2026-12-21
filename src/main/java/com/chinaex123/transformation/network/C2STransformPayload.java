package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端到服务端的形变请求包。
 * <p>
 * 请求形变为某个生物，目标就是当前形态时服务端会取消形变。
 *
 * @param morphId 目标形变 id，与当前形态相同时表示取消形变
 */
public record C2STransformPayload(ResourceLocation morphId) implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 transform。 */
    public static final Type<C2STransformPayload> TYPE = new Type<>(Transformation.id("transform"));

    /** 网络流编解码器，只传输形变 id 一个字段。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, C2STransformPayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取网络包。
         *
         * @param buf 网络缓冲区
         * @return 解码出的形变请求包
         */
        @Override
        public C2STransformPayload decode(RegistryFriendlyByteBuf buf) {
            return new C2STransformPayload(buf.readResourceLocation());
        }

        /**
         * 把网络包写入网络缓冲区。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的形变请求包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, C2STransformPayload payload) {
            buf.writeResourceLocation(payload.morphId());
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<C2STransformPayload> type() {
        return TYPE;
    }
}
