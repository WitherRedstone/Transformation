package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphSounds;
import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩家形变后的音效注入。
 * <p>
 * 在玩家自己的实现上拦截受伤、死亡、落地与脚步声，形变时改用形变生物的音效，人类形态保持原版。
 */
@Mixin(Player.class)
public abstract class PlayerTraitsMixin {

    /**
     * 推进骆驼起身计时器，让起身动画结束前继续按卧姿锁定移动与碰撞箱。
     *
     * @param ci 注入回调
     */
    @Inject(method = "tick()V", at = @At("HEAD"))
    private void transformation$tickCamelRise(CallbackInfo ci) {
        if ((Object) this instanceof Player player) {
            MorphTraits.tickCamelRise(player);
        }
    }

    /**
     * 形变后用形变生物的受伤音效替换玩家受伤音效。
     *
     * @param source 伤害来源
     * @param cir    返回回调，有形变生物时写入对应音效
     */
    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void transformation$morphHurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
        if ((Object) this instanceof Player player) {
            if (MorphTraits.isArmadilloCurled(player)) {
                cir.setReturnValue(SoundEvents.ARMADILLO_HURT_REDUCED);
                return;
            }
            EntityType<?> type = MorphTraits.currentType(player);
            if (type == null) {
                return;
            }
            java.util.Optional<SoundEvent> resolved = MorphSounds.hurtSound(type, player.level(), source);
            if (resolved != null) {
                cir.setReturnValue(resolved.orElse(null));
            }
        }
    }

    /**
     * 形变后用形变生物的死亡音效替换玩家死亡音效。
     *
     * @param cir 返回回调，有形变生物时写入对应音效
     */
    @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
    private void transformation$morphDeathSound(CallbackInfoReturnable<SoundEvent> cir) {
        if ((Object) this instanceof Player player) {
            EntityType<?> type = MorphTraits.currentType(player);
            if (type == null) {
                return;
            }
            java.util.Optional<SoundEvent> resolved = MorphSounds.deathSound(type, player.level());
            if (resolved != null) {
                cir.setReturnValue(resolved.orElse(null));
            }
        }
    }

    /**
     * 形变后用形变生物的落地音效替换玩家落地音效。
     * <p>
     * 玩家类重写了 getFallSounds 且不调用父类实现，必须直接注入玩家类。
     *
     * @param cir 返回回调，有形变生物时写入对应落地音效
     */
    @Inject(method = "getFallSounds", at = @At("HEAD"), cancellable = true)
    private void transformation$morphFallSounds(CallbackInfoReturnable<LivingEntity.Fallsounds> cir) {
        if ((Object) this instanceof Player player) {
            EntityType<?> type = MorphTraits.currentType(player);
            if (type == null) {
                return;
            }
            LivingEntity.Fallsounds fallSounds = MorphSounds.fallSounds(type, player.level());
            if (fallSounds != null) {
                cir.setReturnValue(fallSounds);
            }
        }
    }

    /**
     * 形变后用形变生物的脚步声替换玩家脚步声。
     *
     * @param pos   踩踏的方块位置
     * @param state 踩踏的方块状态
     * @param ci    回调，接管后取消原版玩家脚步声
     */
    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void transformation$morphStepSound(BlockPos pos, BlockState state, CallbackInfo ci) {
        if ((Object) this instanceof Player player) {
            EntityType<?> type = MorphTraits.currentType(player);
            if (type == null) {
                return;
            }
            if (MorphSounds.playStepSound(type, player.level(), player, pos, state)) {
                ci.cancel();
            }
        }
    }
}
