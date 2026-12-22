package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.api.ability.MorphAbilities;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 生物层面的形变特性注入。
 * <p>
 * 玩家处于形变状态时，实体尺寸改为形变生物的真实尺寸（自带眼高），
 * 碰撞箱、镜头高度与交互范围随之变化；怕水生物在接触水时改为会受到水伤害；
 * 蝙蝠形变获得虚拟夜视，鸡形变获得虚拟缓降。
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
                EntityDimensions dimensions = MorphTraits.dimensions(type);
                if (MorphTraits.isCamelSitting(player) || MorphTraits.isCamelRising(player)) {
                    float sittingHeight = Math.max(0.5F, dimensions.height() - 1.43F);
                    float sittingEye = Math.max(0.2F, dimensions.eyeHeight() - 1.43F);
                    dimensions = EntityDimensions.scalable(dimensions.width(), sittingHeight).withEyeHeight(sittingEye);
                }
                cir.setReturnValue(dimensions);
            }
        }
    }

    /**
     * 形变移动限制与美西螈陆地慢爬。
     * <p>
     * 犰狳蜷缩或骆驼卧下时把水平输入清零，只保留竖直分量，
     * 这样行走、游泳、飞行都无法主动位移，重力与落地仍正常；
     * 美西螈在陆地上把水平输入乘 AXOLOTL_LAND_SPEED_FACTOR 回落到原版的慢爬速度，
     * 水陆两栖形变陆地减半、青蛙陆地 ×0.4；猫科形变陆地步行 ×1.25、疾跑补到总计 ×1.75；
     * 驴/马/骡 ×1.2；海豚在水中 ×1.5，其他水中形变不缩放，靠数据包里的 swim_speed 属性放大水中加速度。
     *
     * @param travelVector 原始移动输入向量
     * @return 按形变规则缩放或清零水平分量后的向量
     */
    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 transformation$lockCurledTravel(Vec3 travelVector) {
        if (!((Object) this instanceof Player player)) {
            return travelVector;
        }
        if (MorphTraits.isArmadilloCurled(player) || MorphTraits.isCamelSitting(player)
                || MorphTraits.isCamelRising(player) || MorphAbilities.isSniffing(player)) {
            return new Vec3(0.0D, travelVector.y, 0.0D);
        }
        if (!player.getAbilities().flying && !player.isFallFlying()) {
            EntityType<?> type = MorphTraits.currentType(player);
            double factor = 1.0D;
            if (player.isInWaterOrBubble()) {
                if (MorphTraits.fastSwimmer(type)) {
                    factor = MorphTraits.FAST_SWIMMER_WATER_SPEED_FACTOR;
                }
            } else if (MorphTraits.isAxolotl(player)) {
                factor = MorphTraits.AXOLOTL_LAND_SPEED_FACTOR;
            } else if (MorphTraits.hasAmphibiousSpeed(type)) {
                factor = MorphTraits.AMPHIBIOUS_LAND_SPEED_FACTOR;
            } else if (MorphTraits.hasFrogTraits(type)) {
                factor = MorphTraits.FROG_LAND_SPEED_FACTOR;
            } else if (MorphTraits.isFeline(type)) {
                factor = player.isSprinting() ? MorphTraits.FELINE_SPRINT_FACTOR : MorphTraits.FELINE_WALK_FACTOR;
            } else if (MorphTraits.hasMountSpeed(type)) {
                factor = MorphTraits.MOUNT_WALK_FACTOR;
            } else if (MorphTraits.hasStriderTraits(type) && !player.isInLava()) {
                factor = MorphTraits.STRIDER_LAND_SPEED_FACTOR;
            }
            if (factor != 1.0D) {
                return new Vec3(travelVector.x * factor, travelVector.y, travelVector.z * factor);
            }
        }
        return travelVector;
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
     * 形变为蝙蝠时视为拥有夜视效果，形变为鸡时视为拥有缓降效果。
     * <p>
     * 缓降会让下落速度被限制在很低的值，并在落地前清零摔落距离，实现鸡的延缓下降。
     *
     * @param effect 状态效果
     * @param cir    返回回调，命中虚拟效果时写入 true
     */
    @Inject(method = "hasEffect", at = @At("HEAD"), cancellable = true)
    private void transformation$morphVirtualEffects(Holder<MobEffect> effect, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof Player player)) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (MorphTraits.hasNightVision(type) && MobEffects.NIGHT_VISION.equals(effect)) {
            cir.setReturnValue(true);
        } else if (MorphTraits.hasSlowFalling(type) && MobEffects.SLOW_FALLING.equals(effect)) {
            cir.setReturnValue(true);
        }
    }

    /**
     * 返回虚拟效果实例，供读取效果与界面判断使用。
     *
     * @param effect 状态效果
     * @param cir    返回回调，命中虚拟效果时写入对应效果实例
     */
    @Inject(method = "getEffect", at = @At("HEAD"), cancellable = true)
    private void transformation$morphVirtualEffectInstance(Holder<MobEffect> effect, CallbackInfoReturnable<MobEffectInstance> cir) {
        if (!((Object) this instanceof Player player)) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (MorphTraits.hasNightVision(type) && MobEffects.NIGHT_VISION.equals(effect)) {
            cir.setReturnValue(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
        } else if (MorphTraits.hasSlowFalling(type) && MobEffects.SLOW_FALLING.equals(effect)) {
            cir.setReturnValue(new MobEffectInstance(MobEffects.SLOW_FALLING, 100000, 0, false, false));
        }
    }
}
