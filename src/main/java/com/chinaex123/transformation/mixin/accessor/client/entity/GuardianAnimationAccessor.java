package com.chinaex123.transformation.mixin.accessor.client.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Guardian;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 守卫者模型部件访问器。
 */
@Mixin(Guardian.class)
public interface GuardianAnimationAccessor {

    /**
     * 获取移动状态的实体数据键。
     *
     * @return 移动状态实体数据键
     */
    @Accessor("DATA_ID_MOVING")
    static EntityDataAccessor<Boolean> transformation$movingKey() {
        throw new AssertionError();
    }

    /**
     * 获取当前尾巴动画进度。
     *
     * @return 当前尾巴动画进度
     */
    @Accessor("clientSideTailAnimation")
    float transformation$getClientSideTailAnimation();

    /**
     * 设置当前尾巴动画进度。
     *
     * @param value 新的动画进度
     */
    @Accessor("clientSideTailAnimation")
    void transformation$setClientSideTailAnimation(float value);

    /**
     * 获取上一帧的尾巴动画进度。
     *
     * @return 上一帧的尾巴动画进度
     */
    @Accessor("clientSideTailAnimationO")
    float transformation$getClientSideTailAnimationO();

    /**
     * 设置上一帧的尾巴动画进度。
     *
     * @param value 新的上一帧动画进度
     */
    @Accessor("clientSideTailAnimationO")
    void transformation$setClientSideTailAnimationO(float value);

    /**
     * 获取尾巴动画速度。
     *
     * @return 尾巴动画速度
     */
    @Accessor("clientSideTailAnimationSpeed")
    float transformation$getClientSideTailAnimationSpeed();

    /**
     * 设置尾巴动画速度。
     *
     * @param value 新的动画速度
     */
    @Accessor("clientSideTailAnimationSpeed")
    void transformation$setClientSideTailAnimationSpeed(float value);

    /**
     * 获取当前尖刺动画进度。
     *
     * @return 当前尖刺动画进度
     */
    @Accessor("clientSideSpikesAnimation")
    float transformation$getClientSideSpikesAnimation();

    /**
     * 设置当前尖刺动画进度。
     *
     * @param value 新的动画进度
     */
    @Accessor("clientSideSpikesAnimation")
    void transformation$setClientSideSpikesAnimation(float value);

    /**
     * 获取上一帧的尖刺动画进度。
     *
     * @return 上一帧的尖刺动画进度
     */
    @Accessor("clientSideSpikesAnimationO")
    float transformation$getClientSideSpikesAnimationO();

    /**
     * 设置上一帧的尖刺动画进度。
     *
     * @param value 新的上一帧动画进度
     */
    @Accessor("clientSideSpikesAnimationO")
    void transformation$setClientSideSpikesAnimationO(float value);

    /**
     * 判断客户端是否判定守卫者已触地。
     *
     * @return 已触地返回 true，否则返回 false
     */
    @Accessor("clientSideTouchedGround")
    boolean transformation$getClientSideTouchedGround();

    /**
     * 设置客户端触地标志。
     *
     * @param value 是否触地
     */
    @Accessor("clientSideTouchedGround")
    void transformation$setClientSideTouchedGround(boolean value);
}
