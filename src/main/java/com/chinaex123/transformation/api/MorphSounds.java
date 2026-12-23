package com.chinaex123.transformation.api;

import com.chinaex123.transformation.mixin.accessor.EntitySoundInvoker;
import com.chinaex123.transformation.mixin.accessor.LivingEntitySoundInvoker;
import com.chinaex123.transformation.mixin.accessor.MobSoundInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 形变生物音效工具。
 * <p>
 * 按世界与生物类型缓存假实体，读取生物自身音效供形变玩家复用。
 * SoundOverride 可覆盖音效，缓存由世界卸载与停服钩子清理。
 */
public final class MorphSounds {

    /** 世界内生物类型假实体的缓存，由世界卸载与停服钩子清理。 */
    private static final Map<Level, Map<EntityType<?>, LivingEntity>> PROXIES = new IdentityHashMap<>();

    /** 其他模组注册的音效覆盖，优先于假实体读取结果。 */
    private static final Map<EntityType<?>, SoundOverride> OVERRIDES = new ConcurrentHashMap<>();

    /** 禁止实例化。 */
    private MorphSounds() {
    }

    /**
     * 音效覆盖配置。
     * <p>
     * 音效为 null 时回退生物自身音效，音量与音高为 null 时回退生物默认值。
     *
     * @param hurt    受伤音效
     * @param death   死亡音效
     * @param ambient 环境音效
     * @param step    脚步声
     * @param volume  音量倍率
     * @param pitch   音高倍率
     */
    public record SoundOverride(
            @Nullable SoundEvent hurt,
            @Nullable SoundEvent death,
            @Nullable SoundEvent ambient,
            @Nullable SoundEvent step,
            @Nullable Float volume,
            @Nullable Float pitch
    ) {
    }

    /**
     * 注册生物类型的音效覆盖。
     * <p>
     * 供其他模组联动，后注册覆盖先前注册。
     *
     * @param type     生物实体类型
     * @param override 音效覆盖配置
     */
    public static void registerOverride(EntityType<?> type, SoundOverride override) {
        if (type != null && override != null) {
            OVERRIDES.put(type, override);
        }
    }

    /**
     * 取指定生物类型的音效覆盖。
     *
     * @param type 生物实体类型
     * @return 音效覆盖，未注册时返回 null
     */
    @Nullable
    public static SoundOverride override(EntityType<?> type) {
        return type == null ? null : OVERRIDES.get(type);
    }

    /**
     * 清理指定世界的假实体缓存。
     * <p>
     * 假实体持有世界引用，需在卸载或切换世界时主动移除。
     *
     * @param level 要清理的世界
     */
    public static void clear(Level level) {
        synchronized (PROXIES) {
            PROXIES.remove(level);
        }
    }

    /**
     * 清理全部世界的假实体缓存。
     * <p>
     * 停服或客户端退出时调用。
     */
    public static void clearAll() {
        synchronized (PROXIES) {
            PROXIES.clear();
        }
    }

    /**
     * 取或创建用于读取音效的假实体。
     *
     * @param type  生物实体类型
     * @param level 创建假实体使用的世界
     * @return 假实体，创建失败返回 null
     */
    @Nullable
    public static LivingEntity proxy(EntityType<?> type, Level level) {
        synchronized (PROXIES) {
            Map<EntityType<?>, LivingEntity> byType = PROXIES.computeIfAbsent(level, key -> new HashMap<>());
            if (byType.containsKey(type)) {
                return byType.get(type);
            }
            LivingEntity created = MorphApi.createProbeEntity(type, level);
            if (created != null) {
                byType.put(type, created);
            }
            return created;
        }
    }

    /**
     * 解析受伤音效。
     * <p>
     * 返回 null 表示无覆盖且无假实体，调用方保留原版玩家音效；
     * 返回空 Optional 表示该生物没有受伤音效，应静音。
     *
     * @param type   生物实体类型
     * @param level  生物所在世界
     * @param source 伤害来源
     * @return 解析结果，无法解析时返回 null
     */
    @Nullable
    public static Optional<SoundEvent> hurtSound(EntityType<?> type, Level level, DamageSource source) {
        SoundOverride override = OVERRIDES.get(type);
        if (override != null && override.hurt() != null) {
            return Optional.of(override.hurt());
        }
        LivingEntity proxy = proxy(type, level);
        if (proxy == null) {
            return null;
        }
        return Optional.ofNullable(((LivingEntitySoundInvoker) proxy).transformation$getHurtSound(source));
    }

    /**
     * 解析死亡音效。
     *
     * @param type  生物实体类型
     * @param level 生物所在世界
     * @return 解析结果，无法解析时返回 null
     */
    @Nullable
    public static Optional<SoundEvent> deathSound(EntityType<?> type, Level level) {
        SoundOverride override = OVERRIDES.get(type);
        if (override != null && override.death() != null) {
            return Optional.of(override.death());
        }
        LivingEntity proxy = proxy(type, level);
        if (proxy == null) {
            return null;
        }
        return Optional.ofNullable(((LivingEntitySoundInvoker) proxy).transformation$getDeathSound());
    }

    /**
     * 解析落地音效。
     *
     * @param type  生物实体类型
     * @param level 生物所在世界
     * @return 落地音效，无法解析时返回 null
     */
    @Nullable
    public static LivingEntity.Fallsounds fallSounds(EntityType<?> type, Level level) {
        LivingEntity proxy = proxy(type, level);
        return proxy == null ? null : proxy.getFallSounds();
    }

    /**
     * 判断该生物类型是否有可播放的环境音来源。
     *
     * @param type  生物实体类型
     * @param level 生物所在世界
     * @return 有环境音来源返回 true，否则返回 false
     */
    public static boolean hasAmbientSound(EntityType<?> type, Level level) {
        SoundOverride override = OVERRIDES.get(type);
        if (override != null && override.ambient() != null) {
            return true;
        }
        return proxy(type, level) instanceof Mob;
    }

    /**
     * 取该生物类型的环境音间隔。
     *
     * @param type  生物实体类型
     * @param level 生物所在世界
     * @return 环境音间隔，单位为游戏刻
     */
    public static int ambientInterval(EntityType<?> type, Level level) {
        LivingEntity proxy = proxy(type, level);
        if (proxy instanceof Mob mob) {
            return Math.max(1, mob.getAmbientSoundInterval());
        }
        return 80;
    }

    /**
     * 取该生物类型的环境音效。
     *
     * @param type  生物实体类型
     * @param level 生物所在世界
     * @return 环境音效，没有时返回 null
     */
    @Nullable
    public static SoundEvent ambientSound(EntityType<?> type, Level level) {
        SoundOverride override = OVERRIDES.get(type);
        if (override != null && override.ambient() != null) {
            return override.ambient();
        }
        LivingEntity proxy = proxy(type, level);
        if (proxy instanceof Mob mob) {
            return ((MobSoundInvoker) mob).transformation$getAmbientSound();
        }
        return null;
    }

    /**
     * 取该生物类型的环境音音量。
     *
     * @param type  生物实体类型
     * @param level 生物所在世界
     * @return 音量倍率
     */
    public static float ambientVolume(EntityType<?> type, Level level) {
        SoundOverride override = OVERRIDES.get(type);
        if (override != null && override.volume() != null) {
            return override.volume();
        }
        LivingEntity proxy = proxy(type, level);
        if (proxy != null) {
            return ((LivingEntitySoundInvoker) proxy).transformation$getSoundVolume();
        }
        return 1.0F;
    }

    /**
     * 取该生物类型的环境音音高。
     *
     * @param type  生物实体类型
     * @param level 生物所在世界
     * @return 音高倍率
     */
    public static float ambientPitch(EntityType<?> type, Level level) {
        SoundOverride override = OVERRIDES.get(type);
        if (override != null && override.pitch() != null) {
            return override.pitch();
        }
        LivingEntity proxy = proxy(type, level);
        return proxy != null ? proxy.getVoicePitch() : 1.0F;
    }

    /**
     * 按该生物类型播放一次脚步声。
     * <p>
     * 有脚步覆盖时直接在玩家位置播放，否则由假实体按生物自身逻辑播放。
     *
     * @param type   生物实体类型
     * @param level  生物所在世界
     * @param player 形变玩家
     * @param pos    踩踏的方块位置
     * @param state  踩踏的方块状态
     * @return 已接管脚步声返回 true，否则返回 false
     */
    public static boolean playStepSound(EntityType<?> type, Level level, Player player, BlockPos pos, BlockState state) {
        SoundOverride override = OVERRIDES.get(type);
        if (override != null && override.step() != null) {
            float volume = override.volume() != null ? override.volume() : 1.0F;
            float pitch = override.pitch() != null ? override.pitch() : 1.0F;
            level.playSound(null, player.getX(), player.getY(), player.getZ(), override.step(), SoundSource.PLAYERS, volume, pitch);
            return true;
        }
        LivingEntity proxy = proxy(type, level);
        if (proxy == null) {
            return false;
        }
        proxy.setPos(player.getX(), player.getY(), player.getZ());
        proxy.setOnGround(player.onGround());
        ((EntitySoundInvoker) proxy).transformation$playStepSound(pos, state);
        return true;
    }
}
