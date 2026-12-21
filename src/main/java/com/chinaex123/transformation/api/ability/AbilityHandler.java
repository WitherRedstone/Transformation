package com.chinaex123.transformation.api.ability;

/**
 * 技能处理器。
 * <p>
 * 按技能 id 登记到 MorphAbilities，接收 JSON 里 ability.params 解析出的参数，
 * 返回对应的技能实现。
 */
@FunctionalInterface
public interface AbilityHandler {

    /**
     * 根据参数创建技能实现。
     *
     * @param params 技能参数集合，没有任何参数时为空集合
     * @return 技能实现，参数无法使用时返回 null
     */
    MorphAbility create(AbilityParams params);
}
