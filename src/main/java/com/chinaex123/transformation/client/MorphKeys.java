package com.chinaex123.transformation.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/**
 * 客户端按键定义。
 * <p>
 * 默认按 O 键打开形变与图鉴界面，按 V 键释放当前形变生物的技能。
 */
public final class MorphKeys {

    /** 按键绑定所在的分类，对应语言文件里的分类名。 */
    public static final String CATEGORY = "key.categories.transformation";

    /** 打开形变与图鉴界面的按键，默认绑定 O 键。 */
    public static final KeyMapping OPEN_GUI = new KeyMapping(
            "key.transformation.open_gui",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_O,
            CATEGORY
    );

    /** 释放当前形变生物技能的按键，默认绑定 V 键。 */
    public static final KeyMapping ABILITY = new KeyMapping(
            "key.transformation.ability",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_V,
            CATEGORY
    );
}
