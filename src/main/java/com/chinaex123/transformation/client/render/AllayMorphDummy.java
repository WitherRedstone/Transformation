package com.chinaex123.transformation.client.render;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.level.Level;

/**
 * 悦灵形变专用的客户端假实体。
 */
public final class AllayMorphDummy extends Allay {

    /** 客户端本地跳舞状态，用于跟随附近唱片机播放。 */
    private boolean clientDancing;

    /**
     * 创建悦灵假实体。
     *
     * @param level 假实体所在世界
     */
    public AllayMorphDummy(Level level) {
        super(EntityType.ALLAY, level);
    }

    /**
     * 判断悦灵是否正在跳舞。
     *
     * @return 本地或原版跳舞状态成立时返回 true，否则返回 false
     */
    @Override
    public boolean isDancing() {
        return this.clientDancing || super.isDancing();
    }

    /**
     * 设置客户端本地跳舞状态。
     *
     * @param dancing 附近唱片机正在播放时传 true
     */
    public void setClientDancing(boolean dancing) {
        this.clientDancing = dancing;
    }
}
