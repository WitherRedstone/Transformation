package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 狐狸形变穿过甜浆果丛时取消原版的减速与伤害。
 */
@Mixin(SweetBerryBushBlock.class)
public abstract class SweetBerryBushBlockMixin {

    /**
     * 玩家形变为狐狸时直接跳过甜浆果丛的 entityInside 处理。
     *
     * @param state  方块状态
     * @param level  世界
     * @param pos    方块坐标
     * @param entity 进入方块的实体
     * @param ci     注入回调
     */
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void transformation$ignoreFox(BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (entity instanceof Player player && MorphTraits.hasFoxTerrain(MorphTraits.currentType(player))) {
            ci.cancel();
        }
    }
}
