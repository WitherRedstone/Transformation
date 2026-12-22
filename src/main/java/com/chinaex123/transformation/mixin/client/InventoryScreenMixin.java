package com.chinaex123.transformation.mixin.client;

import com.chinaex123.transformation.client.render.MorphInventoryPreview;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 物品栏玩家预览替换。
 * <p>
 * 玩家形变后，原版物品栏与创造模式物品栏里的玩家模型预览改为渲染形变后的生物。
 * 两者都调用 InventoryScreen.renderEntityInInventoryFollowsMouse，
 * 这里在方法头拦截本地玩家的那次调用，换成假实体并按自身包围盒缩放，
 * 再走原版渲染流程，保留鼠标跟随转头。
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {

    /**
     * 在物品栏预览渲染前尝试替换为形变生物模型。
     * <p>
     * 接管成功时取消原版渲染，否则不干预，交回原版绘制本地玩家模型。
     *
     * @param graphics 绘制上下文
     * @param x1       预览区域左上角 X 坐标
     * @param y1       预览区域左上角 Y 坐标
     * @param x2       预览区域右下角 X 坐标
     * @param y2       预览区域右下角 Y 坐标
     * @param scale    原版传入的缩放值
     * @param yOffset  模型垂直偏移
     * @param mouseX   当前鼠标 X 坐标
     * @param mouseY   当前鼠标 Y 坐标
     * @param entity   原版准备渲染的实体
     * @param ci       注入回调，用于取消原版渲染
     */
    @Inject(method = "renderEntityInInventoryFollowsMouse", at = @At("HEAD"), cancellable = true)
    private static void transformation$renderMorphInInventory(GuiGraphics graphics, int x1, int y1, int x2, int y2,
                                                              int scale, float yOffset, float mouseX, float mouseY,
                                                              LivingEntity entity, CallbackInfo ci) {
        if (MorphInventoryPreview.tryRender(graphics, x1, y1, x2, y2, scale, yOffset, mouseX, mouseY, entity)) {
            ci.cancel();
        }
    }
}
