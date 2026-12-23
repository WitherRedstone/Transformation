package com.chinaex123.transformation.mixin.accessor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 实体音效调用器。
 */
@Mixin(Entity.class)
public interface EntitySoundInvoker {

    /**
     * 按该实体的脚步声逻辑播放一次脚步声。
     *
     * @param pos   踩踏的方块位置
     * @param state 踩踏的方块状态
     */
    @Invoker("playStepSound")
    void transformation$playStepSound(BlockPos pos, BlockState state);
}
