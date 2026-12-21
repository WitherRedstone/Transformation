package com.chinaex123.transformation.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * 形变环境与生物音效的周期逻辑。
 * <p>
 * 服务端每 tick 对形变玩家执行三类被动特性：
 * 亡灵类生物白天在阳光下燃烧（戴头盔先消耗头盔耐久）、
 * 雪傀儡在高温群系持续受伤、按生物环境音间隔随机播放环境音。
 */
public final class MorphEnvironment {

    private MorphEnvironment() {
    }

    /**
     * 每服务端 tick 推进形变玩家的环境特性。
     *
     * @param player 服务端玩家
     */
    public static void tick(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        EntityType<?> type = MorphTraits.currentType(player);
        if (type == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!player.isCreative()) {
            if (MorphTraits.burnsInDaylight(type)) {
                tickSunBurn(player, level);
            }
            if (MorphTraits.meltsInHotBiome(type) && level.getBiome(player.blockPosition()).is(BiomeTags.SNOW_GOLEM_MELTS)) {
                player.hurt(player.damageSources().onFire(), 1.0F);
            }
        }
        tickAmbientSound(player, level, type);
    }

    /**
     * 处理白天阳光下的燃烧与头盔消耗。
     * <p>
     * 满足燃烧条件时，头盔栏有物品就先按随机 0~1 点磨损头盔并抵消本次燃烧，
     * 头盔损坏后清空该栏；没有头盔则点燃 8 秒。
     *
     * @param player 服务端玩家
     * @param level  服务端世界
     */
    private static void tickSunBurn(ServerPlayer player, ServerLevel level) {
        if (!isSunBurnTick(player, level)) {
            return;
        }
        boolean shouldIgnite = true;
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!helmet.isEmpty()) {
            if (helmet.isDamageableItem()) {
                helmet.setDamageValue(helmet.getDamageValue() + level.random.nextInt(2));
                if (helmet.getDamageValue() >= helmet.getMaxDamage()) {
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                }
            }
            shouldIgnite = false;
        }
        if (shouldIgnite) {
            player.igniteForSeconds(8.0F);
        }
    }

    /**
     * 判断当前是否处于亡灵阳光燃烧条件。
     * <p>
     * 与原版生物一致：白天、亮度足够、未在水/细雪中且能看见天空。
     *
     * @param player 服务端玩家
     * @param level  服务端世界
     * @return 应当燃烧返回 true
     */
    private static boolean isSunBurnTick(ServerPlayer player, ServerLevel level) {
        if (!level.isDay() || level.isClientSide) {
            return false;
        }
        float brightness = player.getLightLevelDependentMagicValue();
        BlockPos eyePos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        boolean wet = player.isInWaterRainOrBubble() || player.isInPowderSnow || player.wasInPowderSnow;
        return brightness > 0.5F
                && player.getRandom().nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F
                && !wet
                && level.canSeeSky(eyePos);
    }

    /**
     * 按生物的环境音间隔随机播放环境音。
     * <p>
     * 每 tick 有千分之一概率触发，触发概率随等待时间累积，
     * 触发后把累积值重置为该生物的环境音间隔，模拟原版生物环境音节奏。
     *
     * @param player 服务端玩家
     * @param level  服务端世界
     * @param type   形变生物类型
     */
    private static void tickAmbientSound(ServerPlayer player, ServerLevel level, EntityType<?> type) {
        if (!MorphSounds.hasAmbientSound(type, level)) {
            return;
        }
        int interval = MorphSounds.ambientInterval(type, level);
        var data = MorphApi.data(player);
        int chance = data.ambientSoundChance();
        if (level.random.nextInt(1000) < chance) {
            data.setAmbientSoundChance(-interval);
            SoundEvent sound = MorphSounds.ambientSound(type, level);
            if (sound != null) {
                float volume = MorphSounds.ambientVolume(type, level);
                float pitch = MorphSounds.ambientPitch(type, level);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
            }
        } else {
            data.setAmbientSoundChance(chance + 1);
        }
    }
}
