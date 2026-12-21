package com.chinaex123.transformation.api.ability;

import net.minecraft.server.level.ServerPlayer;

/**
 * 形变生物技能。
 * <p>
 * 每个技能由实现类承载，由 MorphAbilities 按技能 id 登记处理器后供形变 JSON 的 ability 字段调用；
 * 也兼容按生物类型登记的旧方式。技能只在服务端执行，冷却由 MorphApi 统一记录与判定。
 */
public interface MorphAbility {

    /**
     * 释放技能。
     *
     * @param player 释放技能的服务端玩家，当前已形变为对应生物
     * @return 技能成功释放返回 true；因缺少条件没有释放返回 false（不进入冷却）
     */
    boolean use(ServerPlayer player);

    /**
     * 技能冷却时长。
     *
     * @return 冷却时长，单位为游戏刻
     */
    int cooldownTicks();
}
