package com.chinaex123.transformation.client;

import com.chinaex123.transformation.Transformation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * 客户端入口，只在物理客户端加载。
 * <p>
 * 负责注册按键以及客户端渲染与输入事件。
 */
@Mod(value = Transformation.MODID, dist = Dist.CLIENT)
public class TransformationClient {

    /**
     * 构造客户端模组实例并注册事件。
     * <p>
     * 在模组总线注册按键映射，在游戏总线注册渲染与输入监听器。
     *
     * @param modEventBus  模组事件总线，用于注册按键
     * @param modContainer 模组容器，此处不使用
     */
    public TransformationClient(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(ClientMorphEvents::onRegisterKeyMappings);
        ClientMorphEvents.registerGameEvents();
    }
}
