package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 村民与流浪商人形变影响交易价格。
 * <p>
 * 村民形变对所有交易降价 20%，流浪商人形变涨价 10%，对与村民和流浪商人的交易都生效。
 * 构造器里记下交易玩家，setOffers 时按形变给每条报价设置固定议价偏移。
 */
@Mixin(MerchantMenu.class)
public abstract class MerchantTradePriceMixin {

    @Unique
    private Player transformation$trader;

    /** 在构造时记录交易玩家。 */
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V",
            at = @At("TAIL"))
    private void transformation$captureTrader(int containerId, Inventory inventory,
                                              net.minecraft.world.item.trading.Merchant merchant,
                                              CallbackInfo ci) {
        transformation$trader = inventory.player;
    }

    /** 报价同步后按形变修改每条报价的议价偏移。 */
    @Inject(method = "setOffers", at = @At("TAIL"))
    private void transformation$applyTradePrice(MerchantOffers offers, CallbackInfo ci) {
        Player player = transformation$trader;
        if (player == null) {
            return;
        }
        var type = MorphTraits.currentType(player);
        boolean discount = MorphTraits.hasVillagerDiscount(type);
        boolean markup = MorphTraits.hasWandererMarkup(type);
        if (!discount && !markup) {
            return;
        }
        for (MerchantOffer offer : offers) {
            int base = offer.getBaseCostA().getCount();
            if (discount) {
                int cut = Math.max(1, Math.round(base * 0.2F));
                offer.setSpecialPriceDiff(-cut);
            } else {
                int up = Math.max(1, Math.round(base * 0.1F));
                offer.setSpecialPriceDiff(up);
            }
        }
    }
}
