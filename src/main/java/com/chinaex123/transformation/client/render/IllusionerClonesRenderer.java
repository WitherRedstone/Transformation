package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.api.MorphDefinition;
import com.chinaex123.transformation.client.ClientPayloadHandlers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * 第一人称下补画本地玩家幻术师形态的 4 份分身。
 * <p>
 * 第一人称不渲染本地玩家假实体，本体隐身时原版玩家渲染也被跳过
 */
public final class IllusionerClonesRenderer {

    private IllusionerClonesRenderer() {
    }

    /**
     * 仅在第一人称、本地玩家处于幻术师分身状态时绘制。
     *
     * @param event 关卡渲染阶段事件
     */
    public static void renderFirstPerson(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || !minecraft.options.getCameraType().isFirstPerson()
                || !player.isInvisible()) {
            return;
        }
        if (ClientPayloadHandlers.illusionState(player.getId(), player.tickCount) == null) {
            return;
        }
        ResourceLocation morphId = MorphApi.currentMorphId(player).orElse(null);
        MorphDefinition definition = morphId == null ? null : MorphApi.currentDefinition(player).orElse(null);
        if (definition == null || definition.entityType() != net.minecraft.world.entity.EntityType.ILLUSIONER) {
            return;
        }
        LivingEntity dummy = PlayerMorphDummies.get(player, morphId, definition.entityType(),
                definition.variant().orElse(null));
        if (!(dummy instanceof Illusioner)) {
            return;
        }
        Camera camera = event.getCamera();
        var cameraPos = camera.getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = minecraft.renderBuffers().bufferSource();
        EntityRenderer<? super LivingEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(dummy);

        poseStack.pushPose();
        try {
            poseStack.translate(dummy.getX() - cameraPos.x,
                    dummy.getY() - cameraPos.y, dummy.getZ() - cameraPos.z);
            float yaw = Mth.lerp(partialTick, player.yRotO, player.getYRot());
            renderer.render(dummy, yaw, partialTick, poseStack, buffer, LightTexture.FULL_BRIGHT);
            buffer.endBatch();
        } catch (Throwable throwable) {
            Transformation.LOGGER.warn("Failed to render illusioner clones", throwable);
        } finally {
            poseStack.popPose();
        }
    }
}
