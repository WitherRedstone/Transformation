package com.chinaex123.transformation.network;

import com.chinaex123.transformation.Transformation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客户端到服务端的技能释放请求包。
 * <p>
 * 玩家按下技能按键时发送，不携带字段，由服务端按当前形变决定释放哪个技能。
 */
public record C2SAbilityPayload() implements CustomPacketPayload {

    /** 网络包类型标识，使用模组命名空间下的 ability。 */
    public static final Type<C2SAbilityPayload> TYPE = new Type<>(Transformation.id("ability"));

    /** 网络流编解码器，包内没有字段，解码得到固定实例。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SAbilityPayload> STREAM_CODEC = new StreamCodec<>() {
        /**
         * 从网络缓冲区读取技能请求包。
         *
         * @param buf 网络缓冲区
         * @return 技能请求包实例
         */
        @Override
        public C2SAbilityPayload decode(RegistryFriendlyByteBuf buf) {
            return new C2SAbilityPayload();
        }

        /**
         * 把技能请求包写入网络缓冲区。
         * <p>
         * 包内无字段，无需写入数据。
         *
         * @param buf     网络缓冲区
         * @param payload 待编码的技能请求包
         */
        @Override
        public void encode(RegistryFriendlyByteBuf buf, C2SAbilityPayload payload) {
        }
    };

    /**
     * 返回该网络包的类型标识。
     *
     * @return 网络包类型
     */
    @Override
    public Type<C2SAbilityPayload> type() {
        return TYPE;
    }
}
