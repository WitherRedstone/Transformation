package com.chinaex123.transformation.client;

import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.api.MorphDefinition;
import com.chinaex123.transformation.api.MorphSounds;
import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.client.gui.MorphScreen;
import com.chinaex123.transformation.client.render.*;
import com.chinaex123.transformation.mixin.accessor.EntityWaterAccessor;
import com.chinaex123.transformation.mixin.accessor.client.entity.GoatHornAccessor;
import com.chinaex123.transformation.mixin.accessor.client.entity.GuardianBeamAccessor;
import com.chinaex123.transformation.mixin.accessor.client.entity.IronGolemAttackAccessor;
import com.chinaex123.transformation.network.C2SAbilityPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * 客户端事件总入口。
 * <p>
 * 负责按键打开界面、形变后的玩家渲染，以及飘魂特效的推进与渲染。
 */
public final class ClientMorphEvents {

    /** 上一次处理过的客户端世界，用于切换世界时清理音效假实体缓存。 */
    private static ClientLevel lastSoundLevel;

    /** 每个玩家上一次被观察到的形变状态，用于检测形变变化并刷新实体尺寸。 */
    private static final Map<Integer, SeenMorph> LAST_MORPH_IDS = new HashMap<>();

    /**
     * 玩家上一次被观察到的形变状态。
     *
     * @param morphId 当时的形变 id，人类形态为 null
     * @param player  当时观察到的玩家实体实例
     */
    private record SeenMorph(@Nullable ResourceLocation morphId, Player player) {
    }

    private ClientMorphEvents() {
    }

    /**
     * 模组总线事件，注册按键。
     *
     * @param event 按键注册事件
     */
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(MorphKeys.OPEN_GUI);
        event.register(MorphKeys.ABILITY);
    }

    /**
     * 游戏总线事件，仅在客户端注册。
     * <p>
     * 注册客户端 tick、玩家渲染、手臂渲染与关卡渲染阶段监听器。
     */
    public static void registerGameEvents() {
        NeoForge.EVENT_BUS.addListener(ClientMorphEvents::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientMorphEvents::onRenderPlayerPre);
        NeoForge.EVENT_BUS.addListener(ClientMorphEvents::onRenderArm);
        NeoForge.EVENT_BUS.addListener(ClientMorphEvents::onRenderLevelStage);
    }

    /**
     * 客户端 tick 时处理界面快捷键并推进客户端特效。
     * <p>
     * 打开界面的按键只在没有已打开界面且玩家存在时生效，同时推进假实体动画与飘魂特效寿命。
     *
     * @param event 客户端 tick 事件
     */
    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (MorphKeys.OPEN_GUI.consumeClick()) {
            if (minecraft.screen == null && minecraft.player != null) {
                minecraft.setScreen(new MorphScreen());
            }
        }
        while (MorphKeys.ABILITY.consumeClick()) {
            if (minecraft.screen == null && minecraft.player != null
                    && MorphApi.currentMorphId(minecraft.player).isPresent()) {
                PacketDistributor.sendToServer(new C2SAbilityPayload());
            }
        }
        ClientLevel level = minecraft.level;
        if (level != lastSoundLevel) {
            ClientPayloadHandlers.clearCombatVisuals();
        }
        if (level != null) {
            if (lastSoundLevel != level) {
                if (lastSoundLevel != null) {
                    MorphSounds.clear(lastSoundLevel);
                }
                lastSoundLevel = level;
            }
            ensureIllusionerDummies(level);
            PlayerMorphDummies.tick(level);
            refreshChangedDimensions(level);
        } else {
            if (lastSoundLevel != null) {
                MorphSounds.clear(lastSoundLevel);
                lastSoundLevel = null;
            }
            LAST_MORPH_IDS.clear();
        }
        SoulGhostManager.tick();
        GuardianBeamRenderer.tick();
    }

    /**
     * 提前建好所有处于幻术师分身状态的玩家假实体。
     * <p>
     * 第一人称本地玩家不会触发 RenderPlayerEvent.Pre，其他玩家也需要在首帧之前有假实体。
     *
     * @param level 当前客户端世界
     */
    private static void ensureIllusionerDummies(ClientLevel level) {
        for (Player player : level.players()) {
            if (!player.isInvisible()
                    || ClientPayloadHandlers.illusionState(player.getId(), player.tickCount) == null) {
                continue;
            }
            ResourceLocation morphId = MorphApi.currentMorphId(player).orElse(null);
            MorphDefinition definition = morphId == null ? null : MorphApi.currentDefinition(player).orElse(null);
            if (definition != null && definition.entityType() == EntityType.ILLUSIONER) {
                PlayerMorphDummies.get(player, morphId, definition.entityType(), definition.variant().orElse(null));
            }
        }
    }

    /**
     * 检测形变变化并刷新玩家实体尺寸。
     * <p>
     * 逐 tick 比对上帧的形变 id，变化的玩家会重建碰撞箱与眼高。
     *
     * @param level 当前客户端世界
     */
    private static void refreshChangedDimensions(ClientLevel level) {
        LAST_MORPH_IDS.entrySet().removeIf(entry -> !(level.getEntity(entry.getKey()) instanceof Player));
        for (Player player : level.players()) {
            ResourceLocation current = MorphApi.currentMorphId(player).orElse(null);
            SeenMorph seen = LAST_MORPH_IDS.get(player.getId());
            if (seen == null) {
                if (current != null) {
                    player.refreshDimensions();
                }
                LAST_MORPH_IDS.put(player.getId(), new SeenMorph(current, player));
            } else if (seen.player() != player
                    || (current == null ? seen.morphId() != null : !current.equals(seen.morphId()))) {
                LAST_MORPH_IDS.put(player.getId(), new SeenMorph(current, player));
                player.refreshDimensions();
            }
        }
    }

    /**
     * 玩家形变后的第三人称渲染。
     * <p>
     * 取消原版玩家模型渲染，改用假实体渲染目标生物模型，名牌显示玩家自己的名字。
     * 第一人称看自己或旁观时不接管，隐身时仅在幻术师分身期间由原版画 4 份分身。
     *
     * @param event 玩家渲染前事件
     */
    private static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        Minecraft minecraft = Minecraft.getInstance();
        if (player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        if (player.isSpectator()) {
            return;
        }
        ResourceLocation morphId = MorphApi.currentMorphId(player).orElse(null);
        if (morphId == null) {
            return;
        }
        MorphDefinition definition = MorphApi.currentDefinition(player).orElse(null);
        if (definition == null) {
            return;
        }
        EntityType<?> type = definition.entityType();
        if (type == null) {
            return;
        }
        LivingEntity dummy = PlayerMorphDummies.get(player, morphId, type, definition.variant().orElse(null));
        if (dummy == null) {
            return;
        }
        boolean cloneDisplay = player.isInvisible()
                && dummy instanceof Illusioner
                && ClientPayloadHandlers.illusionState(player.getId(), player.tickCount) != null;
        if (player.isInvisible() && !cloneDisplay) {
            return;
        }
        event.setCanceled(true);

        float partialTick = event.getPartialTick();
        syncDummy(dummy, player);
        if (cloneDisplay) {
            dummy.setCustomName(null);
            dummy.setCustomNameVisible(false);
        } else {
            dummy.setCustomName(player.getDisplayName());
            dummy.setCustomNameVisible(true);
        }

        EntityRenderer<? super LivingEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(dummy);
        float yaw = Mth.lerp(partialTick, player.yRotO, player.getYRot());
        renderer.render(dummy, yaw, partialTick, event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
    }

    /**
     * 第一人称形变手臂渲染。
     * <p>
     * 形变状态空手抬手时取消原版玩家手臂，改用形变生物模型的手部部件渲染；无手部部件时不显示手。
     *
     * @param event 手臂渲染事件
     */
    private static void onRenderArm(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        Minecraft minecraft = Minecraft.getInstance();
        if (player != minecraft.player || player.isInvisible() || player.isSpectator()) {
            return;
        }
        ResourceLocation morphId = MorphApi.currentMorphId(player).orElse(null);
        if (morphId == null) {
            return;
        }
        MorphDefinition definition = MorphApi.currentDefinition(player).orElse(null);
        if (definition == null || definition.entityType() == null) {
            return;
        }
        LivingEntity dummy = PlayerMorphDummies.get(player, morphId, definition.entityType(), definition.variant().orElse(null));
        if (dummy == null) {
            return;
        }
        EntityRenderer<? super LivingEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(dummy);
        if (!(renderer instanceof LivingEntityRenderer<?, ?> livingRenderer)) {
            return;
        }
        event.setCanceled(true);
        syncDummy(dummy, player);
        ModelPart playerArm = playerArmPart(minecraft, player, event.getArm());
        MorphFirstPersonArm.render(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(),
                dummy, livingRenderer, event.getArm(), playerArm);
    }

    /**
     * 取玩家模型对应手臂部件，供形变手部渲染对齐枢轴。
     *
     * @param minecraft 客户端实例
     * @param player    玩家
     * @param arm       左手或右手
     * @return 玩家手臂部件，渲染器不是人形模型时返回 null
     */
    @Nullable
    private static ModelPart playerArmPart(Minecraft minecraft, AbstractClientPlayer player, HumanoidArm arm) {
        EntityRenderer<? super AbstractClientPlayer> renderer = minecraft.getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof LivingEntityRenderer<?, ?> living)
                || !(living.getModel() instanceof HumanoidModel<?> humanoid)) {
            return null;
        }
        return arm == HumanoidArm.LEFT ? humanoid.leftArm : humanoid.rightArm;
    }

    /**
     * 关卡渲染阶段事件，在实体渲染之后绘制飘魂特效与第一人称补画。
     *
     * @param event 关卡渲染阶段事件
     */
    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            SoulGhostManager.render(event);
            GuardianBeamRenderer.renderFirstPerson(event);
            IllusionerClonesRenderer.renderFirstPerson(event);
        }
    }

    /**
     * 把玩家当前姿态、朝向、受击与挥手动画搬到假实体上。
     * <p>
     * 行走动画进度在客户端 tick 里单独同步，这里只复制逐帧变化的姿态与动画字段。
     * <p>
     * 陆地扑腾、鱿鱼朝向、凋灵转头、炽足兽冷色、嗅探动画与守卫者激光由假实体自行复刻。
     *
     * @param dummy  形变假实体
     * @param player 对应的玩家
     */
    public static void syncDummy(LivingEntity dummy, Player player) {
        dummy.setPos(player.getX(), player.getY(), player.getZ());
        dummy.xo = player.xo;
        dummy.yo = player.yo;
        dummy.zo = player.zo;
        dummy.setDeltaMovement(player.getDeltaMovement());
        dummy.setOnGround(player.onGround());
        if (MorphTraits.flopsOnLand(dummy.getType()) && player.onGround() && !player.isInWater()
                && !player.isSpectator()) {
            float hop = Math.abs(Mth.sin(player.tickCount * 0.6F)) * 0.12F;
            dummy.setPos(player.getX(), player.getY() + hop, player.getZ());
            dummy.setOnGround(false);
            if (player.tickCount % 20 == 0) {
                dummy.playSound(flopSound(dummy.getType()), 0.35F, 1.0F);
            }
        }
        dummy.setYRot(player.getYRot());
        dummy.setXRot(player.getXRot());
        dummy.yRotO = player.yRotO;
        dummy.xRotO = player.xRotO;
        if (!(dummy instanceof Squid)) {
            dummy.yBodyRot = player.getYRot();
            dummy.yBodyRotO = player.yRotO;
            dummy.yHeadRot = player.getYRot();
            dummy.yHeadRotO = player.yRotO;
        }
        if (dummy instanceof WitherBoss && MorphTraits.hasWitherFlight(dummy.getType())) {
            PlayerMorphDummies.WitherYaw witherYaw = PlayerMorphDummies.witherYaw(player.getId());
            if (witherYaw != null) {
                dummy.setYRot(witherYaw.yaw());
                dummy.yRotO = witherYaw.prevYaw();
                dummy.yBodyRot = witherYaw.yaw();
                dummy.yBodyRotO = witherYaw.prevYaw();
                dummy.yHeadRot = PlayerMorphDummies.witherHeadYaw(witherYaw.yaw(), player.getYRot());
                dummy.yHeadRotO = PlayerMorphDummies.witherHeadYaw(witherYaw.prevYaw(), player.yRotO);
                dummy.setXRot(PlayerMorphDummies.witherHeadPitch(player.getXRot()));
                dummy.xRotO = PlayerMorphDummies.witherHeadPitch(player.xRotO);
            }
        }
        dummy.setSprinting(player.isSprinting());
        dummy.setShiftKeyDown(player.isShiftKeyDown());
        dummy.setSwimming(player.isSwimming());
        dummy.tickCount = player.tickCount;
        dummy.walkAnimation.speedOld = player.walkAnimation.speedOld;
        dummy.walkAnimation.speed = player.walkAnimation.speed;
        dummy.walkAnimation.position = player.walkAnimation.position;
        ((EntityWaterAccessor) dummy).transformation$setWasTouchingWater(player.isInWater());
        if (dummy instanceof Allay || dummy instanceof Fox) {
            dummy.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem());
        }
        if (dummy instanceof Goat goat) {
            int horns = ClientPayloadHandlers.goatHorns(player.getId());
            goat.getEntityData().set(GoatHornAccessor.transformation$leftHornKey(), horns >= 1);
            goat.getEntityData().set(GoatHornAccessor.transformation$rightHornKey(), horns >= 2);
        }
        if (dummy instanceof net.minecraft.world.entity.monster.Strider strider) {
            strider.setSuffocating(!player.isInLava());
        }
        if (dummy instanceof net.minecraft.world.entity.animal.sniffer.Sniffer sniffer) {
            long elapsed = ClientPayloadHandlers.sniffElapsed(player.getId(), player.tickCount);
            if (elapsed >= 0L && elapsed < 50L) {
                sniffer.transitionTo(net.minecraft.world.entity.animal.sniffer.Sniffer.State.SNIFFING);
            } else if (elapsed >= 50L && elapsed < 100L) {
                sniffer.transitionTo(net.minecraft.world.entity.animal.sniffer.Sniffer.State.DIGGING);
            } else {
                sniffer.transitionTo(net.minecraft.world.entity.animal.sniffer.Sniffer.State.IDLING);
                if (elapsed >= 100L) {
                    ClientPayloadHandlers.clearSniff(player.getId());
                }
            }
        }
        if (dummy instanceof net.minecraft.world.entity.monster.Guardian guardian) {
            ClientPayloadHandlers.BeamState beam = ClientPayloadHandlers.beamState(player.getId(), player.tickCount);
            if (beam != null) {
                guardian.getEntityData().set(GuardianBeamAccessor.transformation$attackTargetKey(), beam.targetId());
                ((GuardianBeamAccessor) guardian).transformation$setClientSideCachedAttackTarget(null);
                int tick = (int) Math.min(player.tickCount - beam.startTick(), beam.durationTicks() - 1);
                ((GuardianBeamAccessor) guardian).transformation$setClientSideAttackTime(Math.max(0, tick));
            } else {
                guardian.getEntityData().set(GuardianBeamAccessor.transformation$attackTargetKey(), 0);
                ((GuardianBeamAccessor) guardian).transformation$setClientSideCachedAttackTarget(null);
                ((GuardianBeamAccessor) guardian).transformation$setClientSideAttackTime(0);
            }
        }
        PlayerMorphDummies.applyGuardianHop(dummy, player);
        Pose pose = player.getPose();
        if (dummy instanceof Camel && (MorphTraits.isCamelSitting(player) || MorphTraits.isCamelRising(player))) {
            pose = Pose.SITTING;
        }
        dummy.setPose(pose);
        dummy.swinging = player.swinging;
        dummy.swingTime = player.swingTime;
        dummy.attackAnim = player.attackAnim;
        dummy.oAttackAnim = player.oAttackAnim;
        if (dummy instanceof IronGolem) {
            ((IronGolemAttackAccessor) dummy).transformation$setAttackAnimationTick(
                    PlayerMorphDummies.ironGolemAttackTick(player.getId()));
        }
        dummy.hurtTime = player.hurtTime;
        dummy.hurtDuration = player.hurtDuration;
        dummy.deathTime = player.deathTime;
    }

    /**
     * 取对应鱼类的原版扑腾音效。
     *
     * @param type 鱼类实体类型
     * @return 该类型的扑腾音效，未命中时退回鳕鱼扑腾声
     */
    private static SoundEvent flopSound(EntityType<?> type) {
        if (type == EntityType.SALMON) {
            return SoundEvents.SALMON_FLOP;
        }
        if (type == EntityType.PUFFERFISH) {
            return SoundEvents.PUFFER_FISH_FLOP;
        }
        if (type == EntityType.TROPICAL_FISH) {
            return SoundEvents.TROPICAL_FISH_FLOP;
        }
        if (type == EntityType.TADPOLE) {
            return SoundEvents.TADPOLE_FLOP;
        }
        return SoundEvents.COD_FLOP;
    }
}
