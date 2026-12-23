package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.client.render.JukeboxPlaybackTracker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 唱片机播放状态追踪混入。
 */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    /**
     * 在关卡事件包处理前记录唱片机播放状态。
     *
     * @param packet 关卡事件包
     * @param ci     注入回调
     */
    @Inject(method = "handleLevelEvent(Lnet/minecraft/network/protocol/game/ClientboundLevelEventPacket;)V",
            at = @At("HEAD"))
    private void transformation$trackJukeboxPlayback(ClientboundLevelEventPacket packet, CallbackInfo ci) {
        JukeboxPlaybackTracker.onLevelEvent(packet.getType(), packet.getPos());
    }
}
