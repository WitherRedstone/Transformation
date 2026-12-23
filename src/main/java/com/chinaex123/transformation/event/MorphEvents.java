package com.chinaex123.transformation.event;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.*;
import com.chinaex123.transformation.api.ability.MorphAbilities;
import com.chinaex123.transformation.config.ModCommonConfig;
import com.chinaex123.transformation.network.S2CSoulAbsorbPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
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
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLivingDamagePost);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLivingKnockBack);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onMobEffectApplicable);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onItemUseFinish);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onServerStopped);
        NeoForge.EVENT_BUS.addListener(MorphEvents::onServerStarted);
    }

    /**
     * 每服务端 tick 推进形变玩家的环境特性与被动效果。
     * <p>
     * 兔子形变持续补跳到跳跃提升 III，切回形态后自然消退。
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
            MorphAbilities.tickElderBeam(player);
            MorphAbilities.tickBlazeVolley(player);
            MorphAbilities.leaveSnowTrail(player);
            MorphAbilities.tickEnderDragonBreak(player);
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
     * 犰狳蜷缩按原版公式减伤，旋风人免疫非风弹弹射物、潜影贝免疫全部弹射物，
     * 形变玩家攻击生物时进入敌意状态。
     *
     * @param event 生物即将受到伤害事件
     */
    private static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel)) {
            return;
        }
        if (event.getEntity() instanceof Player victim) {
            if (MorphTraits.isArmadilloCurled(victim)) {
                event.setAmount(Math.max(0.0F, (event.getAmount() - 1.0F) / 2.0F));
            }
            EntityType<?> victimType = MorphTraits.currentType(victim);
            boolean projectile = event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE);
            if (projectile
                    && ((MorphTraits.hasBreezeProjectileImmune(victimType)
                    && !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.WIND_CHARGE))
                    || MorphTraits.hasShulkerProjectileImmune(victimType))) {
                event.setCanceled(true);
                return;
            }
        }
        if (event.getSource().getEntity() instanceof Player player
                && player != event.getEntity()
                && MorphTraits.currentType(player) != null) {
            MorphApi.markHostility(player);
        }
    }

    /**
     * 真实扣血后施加攻击附带效果与潜影贝受伤瞬移。
     * <p>
     * 蜜蜂命中时有概率使目标中毒并自损，洞穴蜘蛛、尸壳、凋零骷髅与凋灵命中时附加对应状态效果。
     *
     * @param event 生物受伤后事件
     */
    private static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel) || event.getNewDamage() <= 0.0F) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer victim
                && MorphTraits.hasShulkerTeleportOnHurt(MorphTraits.currentType(victim))
                && victim.getRandom().nextFloat() < MorphTraits.SHULKER_TELEPORT_CHANCE) {
            shulkerTeleport(victim);
        }
        if (!(event.getSource().getEntity() instanceof Player player)
                || player == event.getEntity()) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (type == null) {
            return;
        }
        if (MorphTraits.poisonOnAttack(type)
                && player.getRandom().nextFloat() < MorphTraits.BEE_POISON_CHANCE) {
            event.getEntity().addEffect(new MobEffectInstance(
                    MobEffects.POISON, MorphTraits.BEE_POISON_TICKS, 0));
            player.hurt(player.damageSources().generic(), MorphTraits.BEE_POISON_SELF_DAMAGE);
        }
        if (MorphTraits.hasCaveSpiderPoison(type)) {
            event.getEntity().addEffect(new MobEffectInstance(
                    MobEffects.POISON, MorphTraits.CAVE_SPIDER_POISON_TICKS, 0));
        }
        if (MorphTraits.hasHuskHunger(type)) {
            event.getEntity().addEffect(new MobEffectInstance(
                    MobEffects.HUNGER, MorphTraits.HUSK_HUNGER_TICKS, 0));
        }
        if (MorphTraits.hasWitherSkeletonWither(type)) {
            event.getEntity().addEffect(new MobEffectInstance(
                    MobEffects.WITHER, MorphTraits.WITHER_SKELETON_WITHER_TICKS, 0));
        }
        if (MorphTraits.hasWitherWither(type)) {
            event.getEntity().addEffect(new MobEffectInstance(
                    MobEffects.WITHER, MorphTraits.WITHER_WITHER_TICKS, 1));
        }
    }

    /**
     * 拦截原版击退并写回精确速度。
     * <p>
     * 在 LivingEntity.hurt 内 knockback 之前已设置 lastHurtByMob，故可直接取到攻击者。
     *
     * @param event 生物击退事件
     */
    private static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel)) {
            return;
        }
        if (!(event.getEntity().getLastHurtByMob() instanceof Player player)
                || event.getEntity() == player) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (!MorphTraits.hasHoglinLaunch(type) && !MorphTraits.hasRavagerKnockback(type)) {
            return;
        }
        LivingEntity target = event.getEntity();
        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length > 1.0E-4D) {
            dx /= length;
            dz /= length;
        } else {
            float yaw = (float) Math.toRadians(player.getYRot());
            dx = Mth.sin(yaw);
            dz = -Mth.cos(yaw);
        }
        event.setCanceled(true);
        if (MorphTraits.hasHoglinLaunch(type)) {
            target.setDeltaMovement(dx * MorphTraits.HOGLIN_LAUNCH_HORIZONTAL,
                    MorphTraits.HOGLIN_LAUNCH_UP, dz * MorphTraits.HOGLIN_LAUNCH_HORIZONTAL);
        } else {
            target.setDeltaMovement(dx * MorphTraits.RAVAGER_KNOCKBACK, 0.1D,
                    dz * MorphTraits.RAVAGER_KNOCKBACK);
        }
        target.hurtMarked = true;
    }

    /**
     * 潜影贝形变受伤后的随机附近瞬移。
     *
     * @param player 服务端形变玩家
     */
    private static void shulkerTeleport(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos origin = player.blockPosition();
        int range = MorphTraits.SHULKER_TELEPORT_RANGE;
        for (int i = 0; i < 5; i++) {
            BlockPos target = origin.offset(
                    Mth.randomBetweenInclusive(player.getRandom(), -range, range),
                    Mth.randomBetweenInclusive(player.getRandom(), -range, range),
                    Mth.randomBetweenInclusive(player.getRandom(), -range, range));
            if (target.getY() <= level.getMinBuildHeight() || !level.isEmptyBlock(target)
                    || !level.getWorldBorder().isWithinBounds(target)) {
                continue;
            }
            AABB box = player.getBoundingBox().move(
                    target.getX() + 0.5D - player.getX(),
                    target.getY() - player.getY(),
                    target.getZ() + 0.5D - player.getZ());
            if (!level.noCollision(player, box)) {
                continue;
            }
            level.playSound(null, origin, SoundEvents.SHULKER_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.teleportTo(level, target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D,
                    java.util.Set.of(), player.getYRot(), player.getXRot());
            level.gameEvent(GameEvent.TELEPORT, origin, GameEvent.Context.of(player));
            return;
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
     * undrownable 标签不消耗氧气；drowns_on_land 标签复刻美西螈干涸，
     * 水中、雨中或气泡柱里回满氧气，陆地每刻消耗 1 点氧气，水下呼吸效果可免疫，创造与旁观除外。
     * 其他水生形变在水中改为可呼吸并回满氧气。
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
     * 氧气降到 -20 时清零并造成 2 点干涸伤害，其他情况交回原版溺水逻辑。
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
     * 伤害来源没有直接实体时用击杀归属兜底；击杀触发被动按标签判定，与是否收录无关；
     * 仅首次收录时提示玩家并在配置开启时广播飘魂特效。
     *
     * @param event 生物死亡事件
     */
    private static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        if (victim instanceof ServerPlayer deadPlayer) {
            deadPlayer.removeEffect(MobEffects.INVISIBILITY);
            MorphAbilities.clearCombatState(deadPlayer);
        }
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer)) {
            killer = victim.getKillCredit();
        }
        if (!(killer instanceof ServerPlayer player)) {
            return;
        }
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
        if (ModCommonConfig.GHOST_EFFECT_ENABLED.get()) {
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
