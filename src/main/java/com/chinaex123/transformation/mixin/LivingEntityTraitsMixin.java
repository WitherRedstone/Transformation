package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 生物层面的形变特性注入。
 * <p>
 * 玩家处于形变状态时，实体尺寸改为形变生物的真实尺寸（自带眼高），
 * 碰撞箱、镜头高度与交互范围随之变化；怕水生物在接触水时改为会受到水伤害。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityTraitsMixin {

    /**
     * 形变后返回形变生物的真实尺寸。
     * <p>
     * 尺寸变化不会自动生效，需要调用 refreshDimensions 才会更新碰撞箱与眼高。
     *
     * @param pose 当前姿态
     * @param cir  返回回调，有有效形变时写入生物尺寸
     */
    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void transformation$morphDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        if ((Object) this instanceof Player player) {
            EntityType<?> type = MorphTraits.currentType(player);
            if (type != null) {
                cir.setReturnValue(MorphTraits.dimensions(type));
            }
        }
    }

    /**
     * 形变后按生物类型决定是否怕水。
     *
     * @param cir 返回回调，怕水时写入 true
     */
    @Inject(method = "isSensitiveToWater", at = @At("HEAD"), cancellable = true)
    private void transformation$morphWaterSensitive(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            EntityType<?> type = MorphTraits.currentType(player);
            if (type != null && MorphTraits.isSensitiveToWater(type)) {
                cir.setReturnValue(true);
            }
        }
    }

    /**
     * 形变为蝙蝠时视为拥有夜视效果。
     *
     * @param effect 状态效果
     * @param cir    返回回调，蝙蝠形变查询夜视时写入 true
     */
    @Inject(method = "hasEffect", at = @At("HEAD"), cancellable = true)
    private void transformation$morphBatNightVision(Holder<MobEffect> effect, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && MobEffects.NIGHT_VISION.equals(effect)
                && MorphTraits.currentType(player) == EntityType.BAT) {
            cir.setReturnValue(true);
        }
    }

    /**
     * 形变为蝙蝠时返回一个永久的夜视效果实例。
     *
     * @param effect 状态效果
     * @param cir    返回回调，蝙蝠形变查询夜视时写入效果实例
     */
    @Inject(method = "getEffect", at = @At("HEAD"), cancellable = true)
    private void transformation$morphBatNightVisionInstance(Holder<MobEffect> effect, CallbackInfoReturnable<MobEffectInstance> cir) {
        if ((Object) this instanceof Player player && MobEffects.NIGHT_VISION.equals(effect)
                && MorphTraits.currentType(player) == EntityType.BAT) {
            cir.setReturnValue(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
        }
    }
}
