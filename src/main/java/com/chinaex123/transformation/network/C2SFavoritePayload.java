package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端到服务端的收藏切换包。
 * <p>
 * 请求切换某个已收录形变的收藏状态。
 *
 * @param morphId 待切换收藏状态的形变 id
 */
public record C2SFavoritePayload(ResourceLocation morphId) implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 favorite。 */
    public static final Type<C2SFavoritePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Transformation.MODID, "favorite"));

    /** 网络流编解码器，只传输形变 id 一个字段。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SFavoritePayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取网络包。
         *
         * @param buf 网络缓冲区
         * @return 解码出的收藏切换包
         */
        @Override
        public C2SFavoritePayload decode(RegistryFriendlyByteBuf buf) {
            return new C2SFavoritePayload(buf.readResourceLocation());
        }

        /**
         * 把网络包写入网络缓冲区。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的收藏切换包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, C2SFavoritePayload payload) {
            buf.writeResourceLocation(payload.morphId());
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<C2SFavoritePayload> type() {
        return TYPE;
    }
}
