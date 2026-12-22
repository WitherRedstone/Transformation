package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.client.render.JukeboxPlaybackTracker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 记录客户端收到的唱片机播放/停止事件，供悦灵形变判断附近是否有唱片在放。
 */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    @Inject(method = "handleLevelEvent(Lnet/minecraft/network/protocol/game/ClientboundLevelEventPacket;)V",
            at = @At("HEAD"))
    private void transformation$trackJukeboxPlayback(ClientboundLevelEventPacket packet, CallbackInfo ci) {
        JukeboxPlaybackTracker.onLevelEvent(packet.getType(), packet.getPos());
    }
}
