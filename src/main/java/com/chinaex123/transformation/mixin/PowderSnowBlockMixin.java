package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 狐狸形变站在细雪上时不陷入其中。
 */
@Mixin(PowderSnowBlock.class)
public abstract class PowderSnowBlockMixin {

    /**
     * 跳过狐狸形变的细雪减速，其余原版逻辑（细雪标记、灭火）保持不变。
     *
     * @param entity 进入细雪的实体
     * @param state  细雪方块状态
     * @param motion 原版减速向量
     */
    @Redirect(method = "entityInside", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;makeStuckInBlock(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/Vec3;)V"))
    private void transformation$noPowderSnowSink(Entity entity, BlockState state, Vec3 motion) {
        if (!(entity instanceof Player player) || !MorphTraits.hasFoxTerrain(MorphTraits.currentType(player))) {
            entity.makeStuckInBlock(state, motion);
        }
    }
}
