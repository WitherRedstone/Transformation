package com.chinaex123.transformation.mixin.accessor;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 生物环境音方法访问器。
 * <p>
 * 环境音是 Mob 的受保护方法，这里通过调用器暴露，
 * 用于按形变生物类型播放对应生物的环境音。
 */
@Mixin(Mob.class)
public interface MobSoundInvoker {

    /**
     * 取该生物的环境音。
     *
     * @return 环境音，生物没有时返回 null
     */
    @Invoker("getAmbientSound")
    SoundEvent transformation$getAmbientSound();
}
