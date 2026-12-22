package com.chinaex123.transformation.client.render;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.level.Level;

/**
 * 悦灵形变专用的客户端假实体。
 */
public final class AllayMorphDummy extends Allay {

    /** 客户端本地跳舞状态，由 PlayerMorphDummies 按附近唱片机的播放状态设置。 */
    private boolean clientDancing;

    public AllayMorphDummy(Level level) {
        super(EntityType.ALLAY, level);
    }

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
