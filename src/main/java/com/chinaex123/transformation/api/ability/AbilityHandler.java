package com.chinaex123.transformation.api.ability;

/**
 * 技能处理器。
 * <p>
 * 按技能 id 登记到 MorphAbilities，接收 JSON 里 ability.params 解析出的参数，
 * 返回对应的技能实现。
 * 通过函数式接口将参数到技能实例的构造过程统一为单一方法，
 * 并结合参数缺失、参数无法使用等边界情况决定是否产出技能。
 */
@FunctionalInterface
public interface AbilityHandler {
    /**
     * 根据参数创建技能实现。
     * <p>
     * 由登记到 MorphAbilities 的处理器按技能 id 调用，
     * 接收 JSON 里 ability.params 解析出的参数集合，
     * 在参数可用时返回对应的技能实现，参数无法使用时返回 null。
     *
     * @param params 技能参数集合，没有任何参数时为空集合
     * @return 技能实现，参数无法使用时返回 null
     */
    MorphAbility create(AbilityParams params);
}
