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
 * 形变后替换实体尺寸、移动限制、攀爬、怕水判定与虚拟状态效果。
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
     * 按形变规则缩放或清零水平移动输入。
     * <p>
     * 蜷缩、卧下或嗅探时清零水平输入；美西螈、两栖、猫科、坐骑等按各自系数缩放。
     *
     * @param travelVector 原始移动输入向量
     * @return 缩放或清零水平分量后的向量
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
            } else if (MorphTraits.hasNightSpeedBoost(type)
                    && player.level().dimensionType().hasSkyLight() && !player.level().isDay()) {
                factor = MorphTraits.NIGHT_SPEED_FACTOR;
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
     * 蜘蛛形变贴墙时视作可攀爬。
     * <p>
     * 复用原版 travel/handleOnClimbable 的攀爬、限速与防摔落逻辑。
     *
     * @param cir 返回回调，贴墙时写入 true
     */
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void transformation$spiderClimb(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player
                && MorphTraits.hasSpiderClimb(MorphTraits.currentType(player))
                && !player.isSpectator()
                && MorphTraits.isNextToWall(player)) {
            cir.setReturnValue(true);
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
     * 蝙蝠形变视为拥有夜视，鸡形变视为拥有缓降。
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
