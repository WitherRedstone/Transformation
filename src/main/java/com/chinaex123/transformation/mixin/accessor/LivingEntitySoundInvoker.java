package com.chinaex123.transformation.mixin.accessor;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 生物音效方法访问器。
 * <p>
 * 受伤、死亡音效与音量是受保护方法，外部无法直接调用，
 * 这里通过调用器暴露，用于按形变生物类型取对应音效。
 */
@Mixin(LivingEntity.class)
public interface LivingEntitySoundInvoker {

    /**
     * 取该生物的受伤音效。
     *
     * @param source 伤害来源
     * @return 受伤音效，可能为 null
     */
    @Invoker("getHurtSound")
    SoundEvent transformation$getHurtSound(DamageSource source);

    /**
     * 取该生物的死亡音效。
     *
     * @return 死亡音效，可能为 null
     */
    @Invoker("getDeathSound")
    SoundEvent transformation$getDeathSound();

    /**
     * 取该生物的语音音量。
     *
     * @return 音量倍率
     */
    @Invoker("getSoundVolume")
    float transformation$getSoundVolume();
}
