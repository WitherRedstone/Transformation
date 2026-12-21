package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 实体层面的形变特性注入。
 * <p>
 * 玩家形变为火焰免疫类生物（烈焰人、岩浆怪、炽足兽等）后，
 * 火焰免疫判定改为返回 true，不再被火焰与岩浆灼烧。
 */
@Mixin(Entity.class)
public abstract class EntityTraitsMixin {

    /**
     * 形变后按生物类型决定火焰免疫。
     *
     * @param cir 返回回调，免疫时写入 true
     */
    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void transformation$morphFireImmune(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            EntityType<?> type = MorphTraits.currentType(player);
            if (type != null && MorphTraits.fireImmune(type)) {
                cir.setReturnValue(true);
            }
        }
    }
}
