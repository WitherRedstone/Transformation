package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 界面氧气条注入。
 * <p>
 * 原版只要玩家眼睛浸在水里就会绘制氧气条，与能否在水下呼吸无关；
 * 岸上窒息形变在水中不消耗氧气，undrownable 形变在水陆都不消耗氧气，
 * 这两种情况都不应显示氧气条；陆地上岸上窒息形变消耗氧气时仍交给原版逻辑按氧气值绘制。
 */
@Mixin(Gui.class)
public abstract class GuiMixin {

    /**
     * 形变后不消耗氧气的场合隐藏氧气条。
     *
     * @param guiGraphics 界面绘制上下文
     * @param ci          回调，命中时取消原版氧气条绘制
     */
    @Inject(method = "renderAirLevel", at = @At("HEAD"), cancellable = true)
    private void transformation$hideAirWhenNotDrowning(GuiGraphics guiGraphics, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.getCameraEntity() instanceof Player player)) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (type == null) {
            return;
        }
        if (MorphTraits.neverDrowns(type)
                || (MorphTraits.drownsOnLand(type) && player.isInWaterOrBubble())) {
            ci.cancel();
        }
    }
}
