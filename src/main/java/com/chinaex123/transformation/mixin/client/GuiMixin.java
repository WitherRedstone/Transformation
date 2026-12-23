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
 * 形变后不消耗氧气时隐藏氧气条，岸上窒息形变在陆地消耗氧气时仍按原版绘制。
 */
@Mixin(Gui.class)
public abstract class GuiMixin {

    /**
     * 不消耗氧气时隐藏氧气条。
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
