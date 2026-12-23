package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.client.ClientPayloadHandlers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 幻术师分身视锥剔除包围盒修正。
 * <p>
 * 隐形幻术师分身会偏离本体位置，扩大剔除包围盒避免分身被提前裁掉。
 */
@Mixin(Entity.class)
public abstract class IllusionCullingMixin {

    /**
     * 为幻术师分身状态下的玩家扩大视锥剔除包围盒。
     *
     * @param cir 回调，命中时写回扩展后的包围盒
     */
    @Inject(method = "getBoundingBoxForCulling", at = @At("HEAD"), cancellable = true)
    private void transformation$illusionCulling(CallbackInfoReturnable<AABB> cir) {
        if ((Object) this instanceof Player player
                && player.isInvisible()
                && MorphTraits.currentType(player) == EntityType.ILLUSIONER
                && ClientPayloadHandlers.illusionState(player.getId(), player.tickCount) != null) {
            cir.setReturnValue(player.getBoundingBox().inflate(3.0D, 0.0D, 3.0D));
        }
    }
}
