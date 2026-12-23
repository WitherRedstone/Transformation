package com.chinaex123.transformation.mixin.accessor;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 生物音效方法调用器。
 * <p>
 * 暴露受保护的受伤、死亡音效与音量方法，供形变假实体按生物类型取音效。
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
