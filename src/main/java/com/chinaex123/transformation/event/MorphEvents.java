package com.chinaex123.transformation.event;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.api.MorphRegistry;
import com.chinaex123.transformation.config.MorphConfig;
import com.chinaex123.transformation.network.S2CSoulAbsorbPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

/**
 * 服务端游戏事件。
 * <p>
 * 负责击杀收录、飘魂特效触发，以及登录和重生后重新应用形变属性。
 */
public final class MorphEvents {

    /** 飘魂特效的广播半径，只发给死亡位置附近的玩家。 */
    private static final double SOUL_EFFECT_RADIUS = 64.0;

    /**
     * 在游戏总线注册所有服务端事件监听器。
     */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onServerStarted);
    }

    /**
     * 服务端启动时统计并打印已加载的形变定义数量。
     *
     * @param event 服务端启动事件
     */
    private static void onServerStarted(ServerStartedEvent event) {
        int count = MorphRegistry.registry(event.getServer().registryAccess())
                .map(registry -> registry.size())
                .orElse(-1);
        Transformation.LOGGER.info("Loaded {} morph definitions from datapacks", count);
    }

    /**
     * 生物死亡时处理击杀收录与飘魂特效。
     * <p>
     * 伤害来源没有直接实体时用击杀归属兜底；只有首次收录才提示玩家，
     * 并在配置开启时向死亡位置附近的玩家广播飘魂特效包。
     *
     * @param event 生物死亡事件
     */
    private static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer)) {
            // 火焰附加、点燃后延迟死亡等伤害来源没有直接实体，用击杀归属兜底
            killer = victim.getKillCredit();
        }
        if (!(killer instanceof ServerPlayer player)) {
            return;
        }
        Optional<ResourceLocation> morphId = MorphApi.morphIdFor(level.registryAccess(), victim.getType());
        if (morphId.isEmpty() || !MorphApi.unlock(player, morphId.get())) {
            return;
        }
        player.displayClientMessage(Component.translatable("transformation.message.unlocked"), true);
        if (MorphConfig.GHOST_EFFECT_ENABLED.get()) {
            S2CSoulAbsorbPayload payload = new S2CSoulAbsorbPayload(
                    BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()),
                    victim.getX(), victim.getY(), victim.getZ(),
                    player.getId()
            );
            PacketDistributor.sendToPlayersNear(level, null, victim.getX(), victim.getY(), victim.getZ(), SOUL_EFFECT_RADIUS, payload);
        }
    }

    /**
     * 玩家重生后重新校验并应用当前形态的属性。
     *
     * @param event 玩家重生事件
     */
    private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MorphApi.refresh(player);
        }
    }

    /**
     * 玩家登录后重新校验并应用当前形态的属性。
     *
     * @param event 玩家登录事件
     */
    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MorphApi.refresh(player);
        }
    }
}
