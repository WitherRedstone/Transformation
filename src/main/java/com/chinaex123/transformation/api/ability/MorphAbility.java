package com.chinaex123.transformation.api.ability;

import net.minecraft.server.level.ServerPlayer;

/**
 * 形变生物技能。
 * <p>
 * 每个技能由实现类承载，由 MorphAbilities 按技能 id 登记处理器后供形变 JSON 的 ability 字段调用；
 * 也兼容按生物类型登记的旧方式。
 * 通过实现类统一释放逻辑与默认冷却，并结合条件不满足等边界情况决定是否进入冷却。
 * 技能只在服务端执行，冷却由 MorphApi 统一记录与判定。
 */
public interface MorphAbility {
    /**
     * 释放技能。
     * <p>
     * 仅由服务端在满足形变与冷却条件后调用，
     * 成功释放时返回 true 并进入冷却，缺少条件没有释放时返回 false 且不进入冷却。
     *
     * @param player 释放技能的服务端玩家，当前已形变为对应生物
     * @return 技能成功释放返回 true；因缺少条件没有释放返回 false（不进入冷却）
     */
    boolean use(ServerPlayer player);

    /**
     * 技能冷却时长。
     * <p>
     * 返回技能自身的默认冷却刻数，由 MorphApi 统一记录与判定，
     * 冷却未满时不再调用 use。
     *
     * @return 冷却时长，单位为游戏刻
     */
    int cooldownTicks();
}
