package com.chinaex123.transformation.event;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.*;
import com.chinaex123.transformation.api.ability.MorphAbilities;
import com.chinaex123.transformation.config.MorphConfig;
import com.chinaex123.transformation.network.S2CSoulAbsorbPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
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
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLivingBreathe);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLivingDrown);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onMobEffectApplicable);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onItemUseFinish);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onServerStopped);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onServerStarted);
    }

    /**
     * 每服务端 tick 推进形变玩家的环境特性。
     *
     * @param event 玩家 tick 后事件
     */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel) {
            MorphEnvironment.tick(player);
            EntityType<?> type = MorphTraits.currentType(player);
            if (MorphTraits.miningFatigueImmune(type) && player.hasEffect(MobEffects.DIG_SLOWDOWN)) {
                player.removeEffect(MobEffects.DIG_SLOWDOWN);
            }
            if (MorphTraits.camelRegeneration(type)
                    && player.getRandom().nextInt(MorphTraits.CAMEL_REGEN_CHANCE_DENOMINATOR) == 0
                    && player.getHealth() < player.getMaxHealth()) {
                player.heal(MorphTraits.CAMEL_REGEN_AMOUNT);
            }
            MorphAbilities.tickGoatCharge(player);
            MorphAbilities.tickSniffDig(player);
            MorphAbilities.leaveSnowTrail(player);
            // 兔子形变持续获得跳跃提升 III，效果每 tick 补到 40 刻，切回形态后自然消退
            if (MorphTraits.hasRabbitJump(type)
                    && (player.getEffect(MobEffects.JUMP) == null
                        || player.getEffect(MobEffects.JUMP).getAmplifier() != MorphTraits.RABBIT_JUMP_AMPLIFIER)) {
                player.addEffect(new MobEffectInstance(MobEffects.JUMP, 40,
                        MorphTraits.RABBIT_JUMP_AMPLIFIER, false, false));
            } else if (MorphTraits.hasRabbitJump(type) && player.getEffect(MobEffects.JUMP).getDuration() < 30) {
                player.addEffect(new MobEffectInstance(MobEffects.JUMP, 40,
                        MorphTraits.RABBIT_JUMP_AMPLIFIER, false, false));
            }
        }
    }

    /**
     * 阻止挖掘疲劳免疫形变获得挖掘疲劳。
     *
     * @param event 状态效果施加判定事件
     */
    private static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof Player player
                && MobEffects.DIG_SLOWDOWN.equals(event.getEffectInstance().getEffect())
                && MorphTraits.miningFatigueImmune(MorphTraits.currentType(player))) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /**
     * 鹦鹉形变吃完曲奇后获得 45 秒中毒 V。
     *
     * @param event 物品使用完成事件
     */
    private static void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (event.getItem().is(Items.COOKIE) && MorphTraits.hasParrotTraits(MorphTraits.currentType(player))) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON,
                    MorphTraits.PARROT_COOKIE_POISON_TICKS, MorphTraits.PARROT_COOKIE_POISON_AMPLIFIER));
        }
    }

    /**
     * 处理受击与攻击相关特性。
     * <p>
     * 玩家形变为犰狳并潜行蜷缩时，按原版犰狳公式把受到的伤害换算为 (伤害 - 1) / 2，
     * 结果不低于 0；形变玩家对生物造成伤害时进入 15 秒敌意状态，
     * 期间原本无视玩家的同类生物会恢复正常索敌与反击；
     * 蜜蜂形变命中时另有 30% 概率使目标中毒 30 秒，成功时自身扣半颗心。
     *
     * @param event 生物即将受到伤害事件
     */
    private static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel)) {
            return;
        }
        if (event.getEntity() instanceof Player victim && MorphTraits.isArmadilloCurled(victim)) {
            event.setAmount(Math.max(0.0F, (event.getAmount() - 1.0F) / 2.0F));
        }
        if (event.getSource().getEntity() instanceof Player player
                && player != event.getEntity()
                && MorphTraits.currentType(player) != null) {
            MorphApi.markHostility(player);
            EntityType<?> type = MorphTraits.currentType(player);
            if (event.getAmount() > 0.0F && MorphTraits.poisonOnAttack(type)
                    && player.getRandom().nextFloat() < MorphTraits.BEE_POISON_CHANCE) {
                event.getEntity().addEffect(new MobEffectInstance(
                        MobEffects.POISON, MorphTraits.BEE_POISON_TICKS, 0));
                player.hurt(player.damageSources().generic(), MorphTraits.BEE_POISON_SELF_DAMAGE);
            }
        }
    }

    /**
     * 世界卸载时清理该世界的音效假实体缓存。
     *
     * @param event 世界卸载事件
     */
    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level level) {
            MorphSounds.clear(level);
        }
    }

    /**
     * 服务端停止时清理全部音效假实体缓存。
     *
     * @param event 服务端停止事件
     */
    private static void onServerStopped(ServerStoppedEvent event) {
        MorphSounds.clearAll();
        MorphAbilities.clearRuntimeState();
    }

    /**
     * 按形变生物处理呼吸与氧气变化。
     * <p>
     * {@code undrownable} 标签的生物在水陆都不消耗氧气；
     * {@code drowns_on_land} 标签的生物复刻原版美西螈的干涸机制：身体在水中、雨中或气泡柱里时回满氧气且不会溺水，
     * 离开这些环境后在陆地上每刻消耗 1 点氧气（沿用玩家默认的 300 点上限，界面约 15 秒逐个消泡），
     * 氧气条在陆地直接可见；创造与旁观不受窒息规则影响。
     * 岸上窒息形变在定义里开启 water_breathing_link 且带有水下呼吸药水效果时，陆地也不消耗氧气。
     * 其他可在水下呼吸的形变（水生生物标签）在水中无法呼吸时改为可以呼吸并回满氧气。
     *
     * @param event 生物呼吸事件
     */
    private static void onLivingBreathe(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (type == null) {
            return;
        }
        if (MorphTraits.neverDrowns(type)) {
            event.setCanBreathe(true);
            event.setRefillAirAmount(player.getMaxAirSupply());
            event.setConsumeAirAmount(0);
            return;
        }
        if (MorphTraits.drownsOnLand(type)) {
            if (player.isCreative() || player.isSpectator()) {
                return;
            }
            if (MorphTraits.waterBreathingLink(player) && player.hasEffect(MobEffects.WATER_BREATHING)) {
                event.setCanBreathe(true);
                event.setRefillAirAmount(player.getMaxAirSupply());
                event.setConsumeAirAmount(0);
                return;
            }
            if (player.isInWaterRainOrBubble()) {
                event.setCanBreathe(true);
                event.setRefillAirAmount(player.getMaxAirSupply());
                event.setConsumeAirAmount(0);
            } else {
                event.setCanBreathe(false);
                event.setRefillAirAmount(0);
                event.setConsumeAirAmount(1);
            }
            return;
        }
        if (event.canBreathe()) {
            return;
        }
        if (MorphTraits.canBreatheUnderwater(type)) {
            event.setCanBreathe(true);
            event.setRefillAirAmount(event.getEntity().getMaxAirSupply());
        }
    }

    /**
     * 岸上窒息形变氧气耗尽时按原版美西螈干涸处理。
     * <p>
     * 氧气降到 -20 时清零并造成 2 点干涸伤害、不喷水泡，
     * 与 Axolotl#handleAirSupply 的陆地干涸一致；其他情况交回原版溺水逻辑。
     *
     * @param event 生物溺水事件
     */
    private static void onLivingDrown(LivingDrownEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (type == null || MorphTraits.neverDrowns(type) || !MorphTraits.drownsOnLand(type)) {
            return;
        }
        event.setCanceled(true);
        if (player.level().isClientSide) {
            return;
        }
        if (player.getAirSupply() <= -20) {
            player.setAirSupply(0);
            player.hurt(player.damageSources().dryOut(), 2.0F);
        }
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
     * 生物死亡时处理击杀收录、击杀触发被动与飘魂特效。
     * <p>
     * 击杀触发被动按当前形变的实体类型标签判定，与是否收录该形变无关；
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
        // 击杀触发被动按标签判定，与是否收录该形变无关
        if (MorphTraits.killRegeneration(MorphTraits.currentType(player))
                && player.getRandom().nextFloat() < MorphTraits.KILL_REGEN_CHANCE) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, MorphTraits.KILL_REGEN_TICKS, 0));
        }
        if (MorphTraits.hasFrogTraits(MorphTraits.currentType(player))
                && victim.getType() == EntityType.MAGMA_CUBE
                && player.getRandom().nextFloat() < MorphTraits.FROGLIGHT_DROP_CHANCE) {
            ItemLike froglight = MorphTraits.froglightForMorph(MorphApi.currentMorphId(player).orElse(null));
            if (froglight != null) {
                victim.spawnAtLocation(new ItemStack(froglight));
            }
        }
        Optional<ResourceLocation> morphId = MorphApi.morphIdFor(level.registryAccess(), victim);
        if (morphId.isEmpty()) {
            return;
        }
        boolean newlyUnlocked = MorphApi.unlock(player, morphId.get());
        MorphApi.recordKill(player, morphId.get());
        if (!newlyUnlocked) {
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
            MorphAbilities.resetGoatState(player);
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
            MorphAbilities.resetGoatState(player);
        }
    }
}
