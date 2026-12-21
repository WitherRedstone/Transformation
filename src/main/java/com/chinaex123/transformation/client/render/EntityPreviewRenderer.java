package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.Transformation;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 界面内实体预览渲染工具，用于绘制卡片里的生物模型。
 * <p>
 * 思路参考原版背包界面的实体预览，在 GUI 姿态栈里居中缩放并渲染假实体。
 * 在此基础上做了按包围盒自适应缩放、模型朝向跟随鼠标且幅度按体型自适应，
 * 并支持裁剪区域与异常保护。
 */
public final class EntityPreviewRenderer {

    /** 卡片预览里模型最宽处因转头产生的水平位移上限，单位为像素，用来按体型反推最大转角。 */
    private static final float SWING_PIXELS = 6.0F;

    /** 最大左右转体角度的上下限，单位为度，窄高体型可到上限，宽长体型按位移上限压到更小角度。 */
    private static final float MIN_YAW_DEG = 15.0F;
    private static final float MAX_YAW_DEG = 60.0F;

    /** 最大上下俯仰角度，单位为度，预览区统一按高度适配，小幅俯仰即可。 */
    private static final float MAX_PITCH_DEG = 20.0F;

    /** 鼠标从预览中心偏移多少像素达到满幅度转体，约半个卡片宽。 */
    private static final float MOUSE_FULL_OFFSET_X = 26.0F;

    /** 鼠标从预览中心偏移多少像素达到满幅度俯仰，约半个预览区高。 */
    private static final float MOUSE_FULL_OFFSET_Y = 16.0F;

    private EntityPreviewRenderer() {
    }

    /**
     * 把实体渲染进指定矩形区域，模型朝向跟随鼠标。
     * <p>
     * 自身会开关裁剪并在 finally 中恢复实体朝向与渲染状态，不影响外部绘制。
     *
     * @param graphics 绘制上下文
     * @param entity   预览用生物实体
     * @param x1       区域左上角 X 坐标
     * @param y1       区域左上角 Y 坐标
     * @param x2       区域右下角 X 坐标
     * @param y2       区域右下角 Y 坐标
     * @param mouseX   当前鼠标 X 坐标
     * @param mouseY   当前鼠标 Y 坐标
     */
    public static void renderInBox(GuiGraphics graphics, LivingEntity entity, int x1, int y1, int x2, int y2,
                                   int mouseX, int mouseY) {
        float centerX = (x1 + x2) / 2.0F;
        float centerY = (y1 + y2) / 2.0F;
        float boxWidth = Math.max(1, x2 - x1);
        float boxHeight = Math.max(1, y2 - y1);
        float scale = fitScale(entity, boxWidth, boxHeight);

        float turnX = smoothUnit((centerX - mouseX) / MOUSE_FULL_OFFSET_X);
        float turnY = smoothUnit((centerY - mouseY) / MOUSE_FULL_OFFSET_Y);
        float maxYawDeg = maxYawDegFor(entity, scale);
        float yawDeg = turnX * maxYawDeg;
        float pitchDeg = turnY * MAX_PITCH_DEG;
        render(graphics, entity, x1, y1, x2, y2, centerX, centerY, scale, yawDeg, pitchDeg);
    }

    /**
     * 把鼠标偏移归一化到负一到一之间后做平滑。
     * <p>
     * 中心附近灵敏，接近满幅度时渐缓。
     *
     * @param value 归一化前的偏移比例
     * @return 平滑后仍在负一到一之间的偏移值
     */
    private static float smoothUnit(float value) {
        float t = Mth.clamp(value, -1.0F, 1.0F);
        return t * (1.5F - 0.5F * t * t);
    }

    /**
     * 按生物体型计算卡片里的最大左右转角。
     * <p>
     * 让模型最宽处因转头在卡片内的横向移动不超过指定像素数。
     * 半宽越宽的体型转角越小，如蜘蛛、马、劫掠兽，窄高体型可转到上限，如人形、鸡、羊。
     *
     * @param entity         预览用生物实体，取其包围盒宽度
     * @param pixelsPerBlock 缩放比例，单位为像素每方块
     * @return 最大左右转角，单位为度
     */
    private static float maxYawDegFor(LivingEntity entity, float pixelsPerBlock) {
        float halfSpanPx = 0.5F * Math.max(entity.getBbWidth(), 0.25F) * pixelsPerBlock;
        float sinMax = halfSpanPx <= 1.0E-4F ? 1.0F : SWING_PIXELS / halfSpanPx;
        float deg = (float) Math.toDegrees(Math.asin(Mth.clamp(sinMax, 0.0F, 1.0F)));
        return Mth.clamp(deg, MIN_YAW_DEG, MAX_YAW_DEG);
    }

    /**
     * 计算让实体完整落在区域内的缩放。
     *
     * @param entity    预览用生物实体，取其包围盒宽高
     * @param boxWidth  区域宽度，单位像素
     * @param boxHeight 区域高度，单位像素
     * @return 缩放比例，单位为像素每方块，并限制在 1 到 40 之间
     */
    private static float fitScale(LivingEntity entity, float boxWidth, float boxHeight) {
        float height = Math.max(entity.getBbHeight(), 0.45F);
        float width = Math.max(entity.getBbWidth(), 0.45F);
        float fit = Math.min((boxHeight * 0.86F) / height, (boxWidth * 0.92F) / width);
        return Mth.clamp(fit, 1.0F, 40.0F);
    }

    /**
     * 实际执行实体渲染。
     * <p>
     * 先备份实体的身体与头颈朝向并按鼠标结果改写，再在裁剪区域内居中缩放渲染；
     * 渲染异常时只记日志跳过该实体，finally 中恢复实体朝向、光照、阴影与姿态栈。
     *
     * @param graphics 绘制上下文
     * @param entity   预览用生物实体
     * @param clipX1   裁剪区左上角 X 坐标
     * @param clipY1   裁剪区左上角 Y 坐标
     * @param clipX2   裁剪区右下角 X 坐标
     * @param clipY2   裁剪区右下角 Y 坐标
     * @param x        模型中心的屏幕 X 坐标
     * @param y        模型中心的屏幕 Y 坐标
     * @param scale    缩放比例，单位为像素每方块
     * @param yawDeg   左右转体角度，单位为度
     * @param pitchDeg 上下俯仰角度，单位为度
     */
    private static void render(GuiGraphics graphics, LivingEntity entity, int clipX1, int clipY1, int clipX2, int clipY2,
                               float x, float y, float scale, float yawDeg, float pitchDeg) {
        graphics.enableScissor(clipX1, clipY1, clipX2, clipY2);
        PoseStack poseStack = graphics.pose();

        float oldBodyRot = entity.yBodyRot;
        float oldBodyRotO = entity.yBodyRotO;
        float oldYRot = entity.getYRot();
        float oldYRotO = entity.yRotO;
        float oldXRot = entity.getXRot();
        float oldXRotO = entity.xRotO;
        float oldHeadRot = entity.yHeadRot;
        float oldHeadRotO = entity.yHeadRotO;

        entity.yBodyRot = 180.0F + yawDeg * 0.85F;
        entity.yBodyRotO = entity.yBodyRot;
        entity.setYRot(180.0F + yawDeg);
        entity.yRotO = entity.getYRot();
        entity.setXRot(-pitchDeg);
        entity.xRotO = entity.getXRot();
        entity.yHeadRot = entity.getYRot();
        entity.yHeadRotO = entity.yHeadRot;

        float entityScale = Math.max(entity.getScale(), 1.0E-4F);
        float poseScale = scale / entityScale;
        Vector3f offset = new Vector3f(0.0F, entity.getBbHeight() / 2.0F, 0.0F);
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf tilt = new Quaternionf().rotateX(pitchDeg * 0.25F * Mth.DEG_TO_RAD);
        pose.mul(tilt);

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();

        poseStack.pushPose();
        PreviewRenderState.begin(entity);
        try {
            poseStack.translate(x, y, 50.0);
            poseStack.scale(poseScale, poseScale, -poseScale);
            poseStack.translate(offset.x, offset.y, offset.z);
            poseStack.mulPose(pose);

            Lighting.setupForEntityInInventory();
            dispatcher.overrideCameraOrientation(tilt.conjugate(new Quaternionf()).rotateY((float) Math.PI));
            dispatcher.setRenderShadow(false);
            RenderSystem.runAsFancy(() -> dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, 1.0F,
                    poseStack, graphics.bufferSource(), 15728880));
            graphics.flush();
        } catch (Throwable throwable) {
            Transformation.LOGGER.warn("Failed to render preview entity {}", entity.getType(), throwable);
        } finally {
            PreviewRenderState.end();
            dispatcher.setRenderShadow(true);
            poseStack.popPose();
            Lighting.setupFor3DItems();

            entity.yBodyRot = oldBodyRot;
            entity.yBodyRotO = oldBodyRotO;
            entity.setYRot(oldYRot);
            entity.yRotO = oldYRotO;
            entity.setXRot(oldXRot);
            entity.xRotO = oldXRotO;
            entity.yHeadRot = oldHeadRot;
            entity.yHeadRotO = oldHeadRotO;
            graphics.disableScissor();
        }
    }
}
