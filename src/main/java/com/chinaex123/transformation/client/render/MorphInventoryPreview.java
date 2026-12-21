package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.api.MorphDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * 原版物品栏与创造模式物品栏里的玩家模型预览。
 * <p>
 * 形变状态下改为渲染形变后的生物假实体，跟随鼠标转头，并按生物体型自适应缩放，
 * 避免大体型生物撑出预览框、小体型缩成一点。
 */
public final class MorphInventoryPreview {

    private MorphInventoryPreview() {
    }

    /**
     * 尝试接管一次玩家预览渲染。
     * <p>
     * 仅替换本地玩家自己的预览，马匹与盔甲架等其他预览不动；
     * 不在形变状态、定义失效或假实体创建失败时交回原版渲染。
     *
     * @param graphics     绘制上下文
     * @param x1           预览区域左上角 X 坐标
     * @param y1           预览区域左上角 Y 坐标
     * @param x2           预览区域右下角 X 坐标
     * @param y2           预览区域右下角 Y 坐标
     * @param vanillaScale 原版传入的缩放值，此处不使用
     * @param yOffset      模型垂直偏移
     * @param mouseX       当前鼠标 X 坐标
     * @param mouseY       当前鼠标 Y 坐标
     * @param entity       原版准备渲染的实体
     * @return 已接管并渲染返回 true，调用方应取消原版渲染；不在形变状态返回 false，交回原版
     */
    public static boolean tryRender(GuiGraphics graphics, int x1, int y1, int x2, int y2, int vanillaScale,
                                    float yOffset, float mouseX, float mouseY, LivingEntity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || entity != player) {
            return false;
        }
        ResourceLocation morphId = MorphApi.currentMorphId(player).orElse(null);
        if (morphId == null) {
            return false;
        }
        MorphDefinition definition = MorphApi.currentDefinition(player).orElse(null);
        if (definition == null) {
            return false;
        }
        EntityType<?> type = definition.entityType();
        if (type == null) {
            return false;
        }
        LivingEntity dummy = PlayerMorphDummies.get(player, morphId, type, definition.variant().orElse(null));
        if (dummy == null) {
            return false;
        }
        dummy.setCustomName(null);
        dummy.setCustomNameVisible(false);
        dummy.setOnGround(true);
        dummy.setDeltaMovement(0.0D, 0.0D, 0.0D);

        float angleX = (float) Math.atan(((x1 + x2) / 2.0F - mouseX) / 40.0F);
        float angleY = (float) Math.atan(((y1 + y2) / 2.0F - mouseY) / 40.0F);
        int scale = fitScale(dummy, Math.max(1, x2 - x1), Math.max(1, y2 - y1));
        PreviewRenderState.begin(dummy);
        try {
            InventoryScreen.renderEntityInInventoryFollowsAngle(graphics, x1, y1, x2, y2, scale, yOffset, angleX, angleY, dummy);
        } finally {
            PreviewRenderState.end();
        }
        return true;
    }

    /**
     * 按预览框与生物包围盒计算缩放。
     * <p>
     * 让不同体型的生物都大致占满预览框，缩放限制在 4 到 56 像素每格之间，
     * 下限保证巨人这类 12 格高的生物在小预览框里也能完整放下。
     *
     * @param dummy     形变后的假实体，取其包围盒宽高
     * @param boxWidth  预览框宽度，单位像素
     * @param boxHeight 预览框高度，单位像素
     * @return 缩放比例，单位像素每方块
     */
    private static int fitScale(LivingEntity dummy, int boxWidth, int boxHeight) {
        float height = Math.max(dummy.getBbHeight(), 0.45F);
        float width = Math.max(dummy.getBbWidth(), 0.45F);
        float fit = Math.min((boxHeight * 0.86F) / height, (boxWidth * 0.92F) / width);
        // 下限为 4 像素每格，巨人 12 格高，在物品栏小预览框里也能完整放下
        return Mth.clamp(Math.round(fit), 4, 56);
    }
}
