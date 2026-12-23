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
 * 村民形变降价 20%，流浪商人形变涨价 10%，通过议价偏移应用到每条报价。
 */
@Mixin(MerchantMenu.class)
public abstract class MerchantTradePriceMixin {

    /** 当前交易界面的玩家，构造时记录。 */
    @Unique
    private Player transformation$trader;

    /**
     * 在构造时记录交易玩家。
     *
     * @param containerId 容器 id
     * @param inventory   玩家物品栏
     * @param merchant    交易对象
     * @param ci          注入回调
     */
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/trading/Merchant;)V",
            at = @At("TAIL"))
    private void transformation$captureTrader(int containerId, Inventory inventory,
                                              net.minecraft.world.item.trading.Merchant merchant,
                                              CallbackInfo ci) {
        transformation$trader = inventory.player;
    }

    /**
     * 报价同步后按形变修改每条报价的议价偏移。
     *
     * @param offers 交易报价列表
     * @param ci     注入回调
     */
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
