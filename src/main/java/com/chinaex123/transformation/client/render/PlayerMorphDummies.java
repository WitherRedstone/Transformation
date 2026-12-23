package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.client.ClientPayloadHandlers;
import com.chinaex123.transformation.mixin.accessor.client.entity.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * 形变假实体管理。
 * <p>
 * 每个客户端玩家对应一个独立假实体，用于第三人称与他人视角下渲染形变后的生物；
 * 独立实例保证行走动画互不污染，每客户端 tick 同步一次动画进度。
 */
public final class PlayerMorphDummies {

    /**
     * 一个玩家的假实体条目。
     *
     * @param morphId 创建该假实体时的形变 id，形态变化时据此重建
     * @param dummy   该玩家专属的假实体
     */
    private record Entry(ResourceLocation morphId, LivingEntity dummy) {
    }

    /** 玩家实体 id 到假实体条目的映射。 */
    private static final Map<Integer, Entry> ENTRIES = new HashMap<>();

    /** 骆驼卧下与起立动画的起始刻和方向，按玩家实体 id 索引。 */
    private static final Map<Integer, CamelPose> CAMEL_POSES = new HashMap<>();

    /** 悦灵形变跳舞状态缓存，按玩家实体 id 索引，每 10 刻重查附近唱片机。 */
    private static final Map<Integer, Boolean> ALLAY_DANCING = new HashMap<>();

    /** 鹦鹉形变跳舞状态缓存，按玩家实体 id 索引，每 10 刻刷新。 */
    private static final Map<Integer, Boolean> PARROT_DANCING = new HashMap<>();

    /** 铁傀儡挥拳动画计时器，按玩家实体 id 索引，值域 10→0。 */
    private static final Map<Integer, Integer> GOLEM_ATTACK_TICKS = new HashMap<>();

    /** 守卫者形变陆地蹦跶的视觉位移状态，按玩家实体 id 索引。 */
    private static final Map<Integer, GuardianHop> GUARDIAN_HOPS = new HashMap<>();

    /** 凋灵形变身体朝向的上一 tick 与当前值，按玩家实体 id 索引。 */
    private static final Map<Integer, WitherYaw> WITHER_YAWS = new HashMap<>();

    /** 已触发本次幻术师分身首轮随机排布的玩家 id，避免包与 tick 错位导致漏排。 */
    private static final Set<Integer> ILLUSION_SHUFFLED = new HashSet<>();

    /** 守卫者陆地起跳的竖直初速度，与原版 Guardian.aiStep 一致。 */
    private static final double GUARDIAN_HOP_UP = 0.5D;

    /** 守卫者陆地起跳的水平抖动上限，避免假实体偏离玩家太远。 */
    private static final double GUARDIAN_HOP_DRIFT = 0.22D;

    /** 守卫者陆地起跳的视觉朝向摆动幅度，单位度。 */
    private static final float GUARDIAN_HOP_YAW = 25.0F;

    /** 悦灵感知唱片机播放的最大距离，与原版通知半径一致。 */
    private static final double ALLAY_JUKEBOX_RANGE = 10.0D;

    /** 青蛙腮部鼓动动画周期，每 10 秒一次。 */
    private static final int FROG_CROAK_PERIOD = 200;

    /** 青蛙腮部鼓动动画持续刻数，略短于原版 3 秒。 */
    private static final int FROG_CROAK_TICKS = 60;

    /** 鱿鱼假实体触手推进速度，取原版随机速度区间的中间值。 */
    private static final float SQUID_TENTACLE_SPEED = 0.15F;

    /** 监守者嗅探动画单次时长，单位毫秒。 */
    private static final long WARDEN_SNIFF_MILLIS = 4160L;

    /** 嗅探兽长嗅探动画单次时长，单位毫秒。 */
    private static final long SNIFFER_SNIFF_MILLIS = 1000L;

    /**
     * 骆驼姿态计时。
     *
     * @param startTick 进入当前姿态时的假实体 tickCount
     * @param sitting   当前是否处于卧下姿态
     */
    private record CamelPose(long startTick, boolean sitting) {
    }

    /**
     * 守卫者形变陆地蹦跶的视觉状态。
     *
     * @param y            当前竖直高度偏移
     * @param prevY        上一 tick 的竖直高度偏移，供逐帧插值
     * @param velocityY    竖直速度
     * @param offsetX      水平视觉偏移 X
     * @param prevOffsetX  上一 tick 的水平视觉偏移 X
     * @param offsetZ      水平视觉偏移 Z
     * @param prevOffsetZ  上一 tick 的水平视觉偏移 Z
     * @param yawOffset    朝向摆动偏移，单位度
     */
    private record GuardianHop(double y, double prevY, double velocityY,
                               double offsetX, double prevOffsetX,
                               double offsetZ, double prevOffsetZ,
                               float yawOffset) {
        /** 静止状态。 */
        static final GuardianHop IDLE = new GuardianHop(0.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 0.0D, 0.0F);
    }

    /**
     * 凋灵形变身体朝向状态。
     *
     * @param prevYaw 上一 tick 的身体朝向，供逐帧插值
     * @param yaw     当前身体朝向，按原版 LivingEntity.tickHeadTurn 向速度方向平滑
     */
    public record WitherYaw(float prevYaw, float yaw) {
    }

    /** 禁止实例化。 */
    private PlayerMorphDummies() {
    }

    /**
     * 取该玩家当前形态对应的假实体，没有或形态变化时新建。
     *
     * @param player  客户端玩家
     * @param morphId 当前形变 id
     * @param type    形变对应的实体类型
     * @return 假实体，创建失败返回 null
     */
    @Nullable
    public static LivingEntity get(Player player, ResourceLocation morphId, EntityType<?> type) {
        return get(player, morphId, type, null);
    }

    /**
     * 取该玩家当前形态对应的假实体，没有或形态变化时按变体新建。
     * <p>
     * 形态切换或重建时清掉旧形态专属的客户端动画状态。
     *
     * @param player  客户端玩家
     * @param morphId 当前形变 id
     * @param type    形变对应的实体类型
     * @param variant 形变定义的变体 NBT，基础形态传 null
     * @return 假实体，创建失败返回 null
     */
    @Nullable
    public static LivingEntity get(Player player, ResourceLocation morphId, EntityType<?> type, @Nullable CompoundTag variant) {
        Entry entry = ENTRIES.get(player.getId());
        if (entry != null && entry.morphId().equals(morphId)) {
            return entry.dummy();
        }
        clearPlayerState(player.getId());
        LivingEntity dummy = EntityDummyPool.create(type, variant, player.level());
        if (dummy == null) {
            ENTRIES.remove(player.getId());
            return null;
        }
        ENTRIES.put(player.getId(), new Entry(morphId, dummy));
        return dummy;
    }

    /**
     * 判断实体是否为玩家形变使用的假实体。
     * <p>
     * 客户端模型 mixin 用这个标记只对形变实体改姿态，真实生物保持原版行为。
     *
     * @param entity 待判断的实体
     * @return 是当前某个玩家的形变假实体返回 true，否则返回 false
     */
    public static boolean isMorphDummy(LivingEntity entity) {
        for (Entry entry : ENTRIES.values()) {
            if (entry.dummy() == entity) {
                return true;
            }
        }
        return false;
    }

    /**
     * 清理已经离开世界或失去形变的条目。
     * <p>
     * 取消形变后玩家不再调用 get，旧假实体必须主动移除，否则相关 tick 逻辑会继续运行。
     *
     * @param level 当前客户端世界，按其中的实体 id 判断条目是否仍然有效
     */
    public static void prune(ClientLevel level) {
        Iterator<Map.Entry<Integer, Entry>> iterator = ENTRIES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, Entry> entry = iterator.next();
            Entity entity = level.getEntity(entry.getKey());
            if (!(entity instanceof Player player) || player.level() != level
                    || MorphApi.currentMorphId(player).isEmpty()) {
                iterator.remove();
                clearPlayerState(entry.getKey());
            }
        }
    }

    /**
     * 清理单个玩家的形态相关客户端运行期状态。
     *
     * @param playerId 玩家实体 id
     */
    private static void clearPlayerState(int playerId) {
        CAMEL_POSES.remove(playerId);
        ALLAY_DANCING.remove(playerId);
        PARROT_DANCING.remove(playerId);
        GOLEM_ATTACK_TICKS.remove(playerId);
        GUARDIAN_HOPS.remove(playerId);
        WITHER_YAWS.remove(playerId);
        ILLUSION_SHUFFLED.remove(playerId);
    }

    /**
     * 每客户端 tick 同步假实体的计时与行走动画。
     * <p>
     * 先清理失效条目，再按玩家的行走速度与计时推进对应的假实体；
     * 每个假实体每 tick 只推进一次。
     *
     * @param level 当前客户端世界
     */
    public static void tick(ClientLevel level) {
        prune(level);
        for (Player player : level.players()) {
            Entry entry = ENTRIES.get(player.getId());
            if (entry == null) {
                continue;
            }
            LivingEntity dummy = entry.dummy();
            dummy.tickCount = player.tickCount;
            dummy.walkAnimation.speedOld = player.walkAnimation.speedOld;
            dummy.walkAnimation.speed = player.walkAnimation.speed;
            dummy.walkAnimation.position = player.walkAnimation.position;
            if (dummy instanceof Chicken chicken) {
                tickChickenWings(chicken, player);
            }
            if (dummy instanceof Parrot parrot) {
                tickParrotWings(parrot, player);
                tickTamableSitting(parrot, player);
            }
            if (dummy instanceof Wolf wolf) {
                tickTamableSitting(wolf, player);
            }
            if (dummy instanceof Cat cat) {
                tickCatLieDown(cat, player);
            }
            if (dummy instanceof Bat bat) {
                tickBatAnimation(bat, player);
            }
            if (dummy instanceof Armadillo armadillo) {
                tickArmadilloShell(armadillo, player);
            }
            if (dummy instanceof Camel camel) {
                tickCamelPose(camel, player);
            }
            if (dummy instanceof Fox fox) {
                tickFoxCrouch(fox, player);
            }
            if (dummy instanceof Frog frog) {
                tickFrog(frog, player);
            }
            if (dummy instanceof Squid squid) {
                tickSquid(squid, player);
            }
            if (dummy instanceof Axolotl axolotl) {
                tickAxolotl(axolotl, player);
            }
            if (dummy instanceof Warden warden) {
                tickWardenSniff(warden, player);
            }
            if (dummy instanceof Sniffer sniffer) {
                tickSnifferSniff(sniffer, player);
            }
            if (dummy instanceof Panda panda) {
                tickPandaSit(panda, player);
            }
            if (dummy instanceof PolarBear bear) {
                tickPolarBearStand(bear, player);
            }
            if (dummy instanceof Shulker shulker) {
                tickShulkerShell(shulker, player);
            }
            if (dummy instanceof Guardian guardian) {
                tickGuardian(guardian, player);
            }
            if (dummy instanceof EnderDragon dragon) {
                tickEnderDragon(dragon, player);
            }
            if (dummy instanceof WitherBoss wither && MorphTraits.hasWitherFlight(dummy.getType())) {
                tickWither(wither, player);
            }
            if (dummy instanceof Illusioner illusioner) {
                tickIllusionerClones(illusioner, player);
            }
            if (dummy instanceof AllayMorphDummy allay) {
                tickAllay(allay, player);
            }
            if (dummy instanceof IronGolem golem) {
                tickIronGolemAttack(golem, player);
            }
        }
    }

    /**
     * 推进铁傀儡形变假实体的挥拳动画计时器。
     * <p>
     * 玩家开始挥手时启动独立的 10 tick 计时器，按原版步长递减，保证挥拳时长与节奏一致。
     *
     * @param golem  铁傀儡形变假实体
     * @param player 对应的玩家
     */
    private static void tickIronGolemAttack(IronGolem golem, Player player) {
        int tick = GOLEM_ATTACK_TICKS.getOrDefault(player.getId(), 0);
        if (player.swinging && player.swingTime == 1) {
            tick = 10;
        } else if (tick > 0) {
            tick--;
        }
        GOLEM_ATTACK_TICKS.put(player.getId(), tick);
        ((IronGolemAttackAccessor) golem).transformation$setAttackAnimationTick(tick);
    }

    /**
     * 取玩家当前铁傀儡挥拳动画的剩余刻数，供逐帧渲染读取。
     *
     * @param playerId 玩家实体 id
     * @return attackAnimationTick 的当前值，未出拳时为 0
     */
    public static int ironGolemAttackTick(int playerId) {
        return GOLEM_ATTACK_TICKS.getOrDefault(playerId, 0);
    }

    /**
     * 同步悦灵形变的手持物品动画与唱片机跳舞状态。
     * <p>
     * 手工推进手持动画的插值字段，跳舞状态用客户端本地标志；
     * 唱片机扫描每 10 刻做一次并缓存结果。
     *
     * @param allay  悦灵形变假实体
     * @param player 对应的玩家
     */
    private static void tickAllay(AllayMorphDummy allay, Player player) {
        allay.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem());
        if (player.tickCount % 10 == 0) {
            ALLAY_DANCING.put(player.getId(), isJukeboxPlayingNearby(player));
        }
        allay.setClientDancing(ALLAY_DANCING.getOrDefault(player.getId(), false));

        AllayHoldingAccessor accessor = (AllayHoldingAccessor) (Object) allay;
        accessor.transformation$setPrevHoldingTicks(accessor.transformation$getHoldingTicks());
        float delta = allay.hasItemInHand() ? 1.0F : -1.0F;
        float next = Mth.clamp(accessor.transformation$getHoldingTicks() + delta, 0.0F, 5.0F);
        accessor.transformation$setHoldingTicks(next);
    }

    /**
     * 判断玩家 10 格内是否有正在播放唱片的唱片机。
     * <p>
     * 优先用客户端 level event 判定，再遍历周围已加载区块的方块实体；
     * 按 JukeboxSongPlayer.isPlaying 判定，唱片播完但仍在机器里时不会继续跳。
     *
     * @param player 对应的玩家
     * @return 范围内有唱片机正在播放返回 true，否则返回 false
     */
    private static boolean isJukeboxPlayingNearby(Player player) {
        if (!(player.level() instanceof ClientLevel level)) {
            return false;
        }
        Vec3 center = player.position();
        if (JukeboxPlaybackTracker.isPlayingNearby(level, center, ALLAY_JUKEBOX_RANGE)) {
            return true;
        }
        int minChunkX = Mth.floor(center.x - ALLAY_JUKEBOX_RANGE) >> 4;
        int maxChunkX = Mth.floor(center.x + ALLAY_JUKEBOX_RANGE) >> 4;
        int minChunkZ = Mth.floor(center.z - ALLAY_JUKEBOX_RANGE) >> 4;
        int maxChunkZ = Mth.floor(center.z + ALLAY_JUKEBOX_RANGE) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof JukeboxBlockEntity jukebox
                            && jukebox.getSongPlayer().isPlaying()
                            && jukebox.getBlockPos().closerToCenterThan(center, ALLAY_JUKEBOX_RANGE)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 推进鹦鹉假实体的扇翅状态。
     * <p>
     * 按玩家是否离地手工推进 flap 字段；唱片机跳舞状态每 10 tick 刷新。
     *
     * @param parrot 鹦鹉形变假实体
     * @param player 对应的玩家
     */
    private static void tickParrotWings(Parrot parrot, Player player) {
        if (player.tickCount % 10 == 0) {
            PARROT_DANCING.put(player.getId(), isJukeboxPlayingNearby(player));
        }
        boolean dancing = PARROT_DANCING.getOrDefault(player.getId(), false);
        parrot.setRecordPlayingNearby(player.blockPosition(), dancing);
        parrot.oFlap = parrot.flap;
        parrot.oFlapSpeed = parrot.flapSpeed;
        boolean airborne = !player.onGround() && !player.isPassenger();
        parrot.flapSpeed += (airborne ? 4.0F : -1.0F) * 0.3F;
        parrot.flapSpeed = Mth.clamp(parrot.flapSpeed, 0.0F, 1.0F);
        if (airborne && parrot.flapping < 1.0F) {
            parrot.flapping = 1.0F;
        }
        parrot.flapping *= 0.9F;
        parrot.flap += parrot.flapping * 2.0F;
    }

    /**
     * 推进蝙蝠假实体的飞行动画状态。
     * <p>
     * 按玩家是否落地切换 resting，并手工启停飞行与倒挂动画。
     *
     * @param bat    蝙蝠形变假实体
     * @param player 对应的玩家
     */
    private static void tickBatAnimation(Bat bat, Player player) {
        boolean resting = player.onGround();
        if (bat.isResting() != resting) {
            bat.setResting(resting);
        }
        if (resting) {
            bat.flyAnimationState.stop();
            bat.restAnimationState.startIfStopped(bat.tickCount);
        } else {
            bat.restAnimationState.stop();
            bat.flyAnimationState.startIfStopped(bat.tickCount);
        }
    }

    /**
     * 推进骆驼假实体的卧下与起立姿态动画。
     * <p>
     * 潜行时先播 40 刻卧下动画再进入卧姿循环，松开后播 52 刻起立动画，
     * 与 CamelAnimation 的时长一致；手工启停动画并补卧下、起立音效。
     *
     * @param camel  骆驼形变假实体
     * @param player 对应的玩家
     */
    private static void tickCamelPose(Camel camel, Player player) {
        boolean sitting = player.isShiftKeyDown() && !player.getAbilities().flying;
        CamelPose pose = CAMEL_POSES.get(player.getId());
        if (sitting) {
            if (pose == null || !pose.sitting()) {
                pose = new CamelPose(camel.tickCount, true);
                CAMEL_POSES.put(player.getId(), pose);
                camel.sitAnimationState.start(camel.tickCount);
                camel.sitPoseAnimationState.stop();
                camel.sitUpAnimationState.stop();
                camel.idleAnimationState.stop();
                camel.dashAnimationState.stop();
                player.playSound(SoundEvents.CAMEL_SIT, 1.0F, 1.0F);
            }
            long elapsed = camel.tickCount - pose.startTick();
            camel.sitUpAnimationState.stop();
            camel.idleAnimationState.stop();
            camel.dashAnimationState.stop();
            if (elapsed < 40L) {
                camel.sitAnimationState.startIfStopped(camel.tickCount);
                camel.sitPoseAnimationState.stop();
            } else {
                camel.sitAnimationState.stop();
                camel.sitPoseAnimationState.startIfStopped(camel.tickCount);
            }
            return;
        }
        if (pose != null && pose.sitting()) {
            pose = new CamelPose(camel.tickCount, false);
            CAMEL_POSES.put(player.getId(), pose);
            camel.sitAnimationState.stop();
            camel.sitPoseAnimationState.stop();
            camel.sitUpAnimationState.start(camel.tickCount);
            player.playSound(SoundEvents.CAMEL_STAND, 1.0F, 1.0F);
        }
        if (pose != null && !pose.sitting()) {
            if (camel.tickCount - pose.startTick() < 52L) {
                camel.sitUpAnimationState.startIfStopped(camel.tickCount);
            } else {
                camel.sitUpAnimationState.stop();
                CAMEL_POSES.remove(player.getId());
            }
        }
    }

    /**
     * 判断玩家当前是否处于可播放潜行动作的状态。
     * <p>
     * 蹲下、旁观或创造飞行时不算，避免在空中或旁观视角里摆出落地动作。
     *
     * @param player 对应的玩家
     * @return 可以播放潜行动作返回 true，否则返回 false
     */
    private static boolean isSneakPose(Player player) {
        return player.isShiftKeyDown() && !player.isSpectator() && !player.getAbilities().flying;
    }

    /**
     * 同步驯服动物形变假实体的坐姿。
     * <p>
     * 玩家潜行时让狼、鹦鹉坐下，松开后恢复站立；假实体不进入世界，需手工切换。
     *
     * @param animal 驯服动物形变假实体
     * @param player 对应的玩家
     */
    private static void tickTamableSitting(TamableAnimal animal, Player player) {
        boolean sitting = isSneakPose(player);
        if (animal.isInSittingPose() != sitting) {
            animal.setInSittingPose(sitting);
            animal.setOrderedToSit(sitting);
        }
    }

    /**
     * 同步狐狸形变假实体的蹲伏状态。
     * <p>
     * 玩家潜行时设为蹲伏，FoxModel 收起前腿、压低身体并停止头部跟踪；松开后恢复。
     *
     * @param fox    狐狸形变假实体
     * @param player 对应的玩家
     */
    private static void tickFoxCrouch(Fox fox, Player player) {
        boolean crouching = isSneakPose(player);
        if (fox.isCrouching() != crouching) {
            fox.setIsCrouching(crouching);
        }
    }

    /**
     * 推进青蛙形变假实体的常态腮部鼓动、潜行伸舌与水中待机动画。
     *
     * @param frog   青蛙形变假实体
     * @param player 对应的玩家
     */
    private static void tickFrog(Frog frog, Player player) {
        int phase = Math.floorMod(player.tickCount, FROG_CROAK_PERIOD);
        frog.croakAnimationState.animateWhen(phase < FROG_CROAK_TICKS, player.tickCount);
        frog.tongueAnimationState.animateWhen(isSneakPose(player), player.tickCount);
        frog.swimIdleAnimationState.animateWhen(
                player.isInWaterOrBubble() && !player.walkAnimation.isMoving(), player.tickCount);
    }

    /**
     * 推进鱿鱼形变假实体的触手与身体姿态。
     * <p>
     * 假实体不跑 aiStep，这里复刻 Squid.aiStep 的动画字段，避免触手完全不动。
     *
     * @param squid  鱿鱼或发光鱿鱼形变假实体
     * @param player 对应的玩家
     */
    private static void tickSquid(Squid squid, Player player) {
        squid.xBodyRotO = squid.xBodyRot;
        squid.zBodyRotO = squid.zBodyRot;
        squid.oldTentacleMovement = squid.tentacleMovement;
        squid.oldTentacleAngle = squid.tentacleAngle;
        squid.tentacleMovement += SQUID_TENTACLE_SPEED;
        if (squid.tentacleMovement > Mth.PI * 2.0F) {
            squid.tentacleMovement -= Mth.PI * 2.0F;
        }

        Vec3 velocity = player.getDeltaMovement();
        if (player.isInWaterOrBubble()) {
            float phase = squid.tentacleMovement / Mth.PI;
            squid.tentacleAngle = phase < 1.0F
                    ? Mth.sin(phase * phase * Mth.PI) * Mth.PI * 0.25F
                    : 0.0F;
            double horizontal = velocity.horizontalDistance();
            squid.zBodyRot += Mth.PI * 1.5F * (float) Math.min(1.0D, horizontal * 2.0D);
            float targetX = (float) -Mth.atan2(horizontal, velocity.y) * (180.0F / Mth.PI);
            squid.xBodyRot += (targetX - squid.xBodyRot) * 0.1F;
            if (horizontal > 1.0E-4D) {
                float targetY = (float) -Mth.atan2(velocity.x, velocity.z) * (180.0F / Mth.PI);
                squid.yBodyRotO = squid.yBodyRot;
                squid.yBodyRot += Mth.wrapDegrees(targetY - squid.yBodyRot) * 0.1F;
                squid.yHeadRot = squid.yBodyRot;
                squid.yHeadRotO = squid.yBodyRotO;
            }
        } else {
            squid.tentacleAngle = Mth.abs(Mth.sin(squid.tentacleMovement)) * Mth.PI * 0.25F;
            squid.xBodyRot += (-90.0F - squid.xBodyRot) * 0.02F;
        }
    }

    /**
     * 同步美西螈形变假实体的装死状态。
     *
     * @param axolotl 美西螈形变假实体
     * @param player  对应的玩家
     */
    private static void tickAxolotl(Axolotl axolotl, Player player) {
        boolean playingDead = isSneakPose(player);
        if (axolotl.isPlayingDead() != playingDead) {
            axolotl.setPlayingDead(playingDead);
        }
    }

    /**
     * 推进监守者形变假实体的嗅探动画。
     * <p>
     * 潜行时循环播放 WARDEN_SNIFF 动画（单次 4.16 秒），松开潜行立即停止。
     *
     * @param warden 监守者形变假实体
     * @param player 对应的玩家
     */
    private static void tickWardenSniff(Warden warden, Player player) {
        if (!isSneakPose(player)) {
            warden.sniffAnimationState.stop();
            return;
        }
        AnimationState sniff = warden.sniffAnimationState;
        if (!sniff.isStarted() || sniff.getAccumulatedTime() >= WARDEN_SNIFF_MILLIS) {
            sniff.start(warden.tickCount);
        }
    }

    /**
     * 推进嗅探兽形变假实体的嗅探动画。
     * <p>
     * 潜行时循环播放 SNIFFER_LONGSNIFF 动画（单次 1 秒），松开潜行立即停止。
     *
     * @param sniffer 嗅探兽形变假实体
     * @param player  对应的玩家
     */
    private static void tickSnifferSniff(Sniffer sniffer, Player player) {
        if (!isSneakPose(player)) {
            sniffer.sniffingAnimationState.stop();
            return;
        }
        AnimationState sniff = sniffer.sniffingAnimationState;
        if (!sniff.isStarted() || sniff.getAccumulatedTime() >= SNIFFER_SNIFF_MILLIS) {
            sniff.start(sniffer.tickCount);
        }
    }

    /**
     * 同步猫形变假实体的趴下状态并推进趴下过渡。
     * <p>
     * 玩家潜行时设为趴下，并按原版步长手工推进 lieDownAmount 过渡值以平滑切换。
     *
     * @param cat    猫形变假实体
     * @param player 对应的玩家
     */
    private static void tickCatLieDown(Cat cat, Player player) {
        boolean lying = isSneakPose(player);
        if (cat.isLying() != lying) {
            cat.setLying(lying);
        }
        cat.lieDownAmountO = cat.lieDownAmount;
        cat.lieDownAmountOTail = cat.lieDownAmountTail;
        if (cat.isLying()) {
            cat.lieDownAmount = Math.min(1.0F, cat.lieDownAmount + 0.15F);
            cat.lieDownAmountTail = Math.min(1.0F, cat.lieDownAmountTail + 0.08F);
        } else {
            cat.lieDownAmount = Math.max(0.0F, cat.lieDownAmount - 0.22F);
            cat.lieDownAmountTail = Math.max(0.0F, cat.lieDownAmountTail - 0.13F);
        }
    }

    /**
     * 同步熊猫形变假实体的坐下状态并推进坐下过渡。
     * <p>
     * 玩家潜行时让假实体坐下，并按原版步长手工推进 sitAmount 过渡值以平滑切换。
     *
     * @param panda  熊猫形变假实体
     * @param player 对应的玩家
     */
    private static void tickPandaSit(Panda panda, Player player) {
        boolean sitting = isSneakPose(player);
        if (panda.isSitting() != sitting) {
            panda.sit(sitting);
        }
        panda.sitAmountO = panda.sitAmount;
        if (panda.isSitting()) {
            panda.sitAmount = Math.min(1.0F, panda.sitAmount + 0.15F);
        } else {
            panda.sitAmount = Math.max(0.0F, panda.sitAmount - 0.19F);
        }
    }

    /**
     * 同步北极熊形变假实体的站立状态并推进站立过渡。
     * <p>
     * 玩家潜行时让假实体站立，并按原版步长手工推进站立动画比例以平滑切换。
     *
     * @param bear   北极熊形变假实体
     * @param player 对应的玩家
     */
    private static void tickPolarBearStand(PolarBear bear, Player player) {
        boolean standing = isSneakPose(player);
        if (bear.isStanding() != standing) {
            bear.setStanding(standing);
        }
        bear.clientSideStandAnimationO = bear.clientSideStandAnimation;
        if (bear.isStanding()) {
            bear.clientSideStandAnimation = Mth.clamp(bear.clientSideStandAnimation + 1.0F, 0.0F, 6.0F);
        } else {
            bear.clientSideStandAnimation = Mth.clamp(bear.clientSideStandAnimation - 1.0F, 0.0F, 6.0F);
        }
    }

    /**
     * 同步潜影贝形变假实体的合壳状态并推进开合过渡。
     * <p>
     * 玩家潜行时把 peek 目标设为 100（壳完全合上），松开后设回 0；
     * 按原版 0.05 每刻步长手工推进开合插值。
     *
     * @param shulker 潜影贝形变假实体
     * @param player  对应的玩家
     */
    private static void tickShulkerShell(Shulker shulker, Player player) {
        boolean closed = isSneakPose(player);
        shulker.getEntityData().set(Shulker.DATA_PEEK_ID, (byte) (closed ? 100 : 0));
        shulker.currentPeekAmountO = shulker.currentPeekAmount;
        float target = closed ? 1.0F : 0.0F;
        if (shulker.currentPeekAmount != target) {
            if (shulker.currentPeekAmount > target) {
                shulker.currentPeekAmount = Mth.clamp(shulker.currentPeekAmount - 0.05F, target, 1.0F);
            } else {
                shulker.currentPeekAmount = Mth.clamp(shulker.currentPeekAmount + 0.05F, 0.0F, target);
            }
        }
    }

    /**
     * 按原版 EnderDragon.aiStep 客户端分支推进末影龙假实体的扑翼与轨迹缓冲。
     * <p>
     * 按玩家真实速度复刻扑翼频率并写入轨迹，悬停与落地改用慢速摆翼；
     * yaw 需 +180 才与玩家视角一致，翼声只在飞行时按玩家坐标播放。
     *
     * @param dragon 末影龙形变假实体
     * @param player 对应的玩家
     */
    private static void tickEnderDragon(EnderDragon dragon, Player player) {
        Vec3 motion = player.getDeltaMovement();
        boolean flying = player.getAbilities().flying;
        dragon.oFlapTime = dragon.flapTime;
        double horizontalSpeed = motion.horizontalDistance();
        float flap;
        if (!flying || (horizontalSpeed < 0.1D && Math.abs(motion.y) < 0.1D)) {
            flap = MorphTraits.ENDER_DRAGON_IDLE_FLAP;
        } else {
            flap = (float) (0.2F / (horizontalSpeed * 10.0F + 1.0F) * Math.pow(2.0, motion.y));
            flap = Math.min(flap, MorphTraits.ENDER_DRAGON_FLAP_MAX);
        }
        dragon.flapTime += dragon.inWall ? flap * 0.5F : flap;
        double yaw = player.getYRot() + 180.0D;
        double y = player.getY();
        if (dragon.posPointer < 0) {
            for (double[] position : dragon.positions) {
                position[0] = yaw;
                position[1] = y;
            }
        }
        if (++dragon.posPointer == dragon.positions.length) {
            dragon.posPointer = 0;
        }
        dragon.positions[dragon.posPointer][0] = yaw;
        dragon.positions[dragon.posPointer][1] = y;
        if (flying && dragon.isFlapping() && !dragon.isSilent()) {
            dragon.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENDER_DRAGON_FLAP, dragon.getSoundSource(), 2.0F,
                    0.8F + dragon.getRandom().nextFloat() * 0.3F, false);
        }
    }

    /**
     * 按原版 WitherBoss.aiStep 与 LivingEntity.tickHeadTurn 推进凋灵形变的身体与三个头颅朝向。
     * <p>
     * 身体按 0.3 系数朝速度方向平滑转向，静止时朝玩家视角；
     * 头颅目标为身体朝向叠加不超过 ±50° 的视角偏移，再按原版角速度上限逼近。
     *
     * @param wither 凋灵形变假实体
     * @param player 对应的玩家
     */
    private static void tickWither(WitherBoss wither, Player player) {
        WitherYaw state = WITHER_YAWS.get(player.getId());
        float yaw;
        if (state == null) {
            yaw = player.getYRot();
        } else {
            yaw = state.yaw();
            double dx = player.getX() - player.xo;
            double dz = player.getZ() - player.zo;
            float target = dx * dx + dz * dz > 0.0025D
                    ? (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F
                    : player.getYRot();
            yaw += Mth.wrapDegrees(target - yaw) * MorphTraits.WITHER_BODY_YAW_TURN;
        }
        WITHER_YAWS.put(player.getId(), new WitherYaw(state == null ? yaw : state.yaw(), yaw));
        float headYawTarget = witherHeadYaw(yaw, player.getYRot());
        float headPitchTarget = witherHeadPitch(player.getXRot());
        WitherHeadAccessor accessor = (WitherHeadAccessor) wither;
        float[] yHeads = accessor.transformation$yRotHeads();
        float[] xHeads = accessor.transformation$xRotHeads();
        for (int i = 0; i < yHeads.length; i++) {
            if (state == null) {
                yHeads[i] = headYawTarget;
                xHeads[i] = headPitchTarget;
            } else {
                yHeads[i] = rotlerpDegrees(yHeads[i], headYawTarget,
                        MorphTraits.WITHER_HEAD_YAW_MAX_DEG);
                xHeads[i] = rotlerpDegrees(xHeads[i], headPitchTarget,
                        MorphTraits.WITHER_HEAD_PITCH_MAX_DEG);
            }
        }
    }

    /**
     * 取凋灵形变身体朝向的逐帧插值状态。
     *
     * @param playerId 玩家实体 id
     * @return 上一 tick 与当前身体朝向，非凋灵形变返回 null
     */
    @Nullable
    public static WitherYaw witherYaw(int playerId) {
        return WITHER_YAWS.get(playerId);
    }

    /**
     * 计算凋灵头颅相对身体允许的世界偏航角，限制在原版 ±50° 内。
     *
     * @param bodyYaw   身体朝向，单位度
     * @param playerYaw 玩家视角偏航，单位度
     * @return 头颅世界偏航，单位度
     */
    public static float witherHeadYaw(float bodyYaw, float playerYaw) {
        float offset = Mth.clamp(Mth.wrapDegrees(playerYaw - bodyYaw),
                -MorphTraits.WITHER_HEAD_MAX_VIEW_OFFSET, MorphTraits.WITHER_HEAD_MAX_VIEW_OFFSET);
        return bodyYaw + offset;
    }

    /**
     * 计算凋灵头颅允许的俯仰角，限制在 ±40° 内。
     *
     * @param playerPitch 玩家视角俯仰，单位度
     * @return 头颅俯仰，单位度
     */
    public static float witherHeadPitch(float playerPitch) {
        return Mth.clamp(playerPitch, -MorphTraits.WITHER_HEAD_PITCH_MAX_DEG,
                MorphTraits.WITHER_HEAD_PITCH_MAX_DEG);
    }

    /**
     * 按原版 WitherBoss.rotlerp 限制每 tick 的角度变化量。
     *
     * @param angle       当前角度
     * @param targetAngle 目标角度，单位度
     * @param max         单 tick 最大变化量，单位度
     * @return 插值后的角度
     */
    private static float rotlerpDegrees(float angle, float targetAngle, float max) {
        float delta = Mth.wrapDegrees(targetAngle - angle);
        return angle + Mth.clamp(delta, -max, max);
    }

    /**
     * 推进守卫者（含远古守卫者）形变假实体的尾巴、刺、水中气泡与陆地蹦跶。
     * <p>
     * 逐 tick 推进尾巴与刺的动画字段，并同步 isMoving 使水中游动加速并生成气泡；
     * 陆地起跳只作用在视觉偏移上，不影响玩家真实移动。
     *
     * @param guardian 守卫者形变假实体
     * @param player   对应的玩家
     */
    private static void tickGuardian(Guardian guardian, Player player) {
        GuardianAnimationAccessor accessor = (GuardianAnimationAccessor) guardian;
        boolean inWater = player.isInWater();
        boolean inWaterOrBubble = player.isInWaterOrBubble();
        boolean moving = player.walkAnimation.isMoving()
                || player.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4D;
        guardian.getEntityData().set(GuardianAnimationAccessor.transformation$movingKey(), moving);

        accessor.transformation$setClientSideTailAnimationO(accessor.transformation$getClientSideTailAnimation());
        if (!inWater) {
            accessor.transformation$setClientSideTailAnimationSpeed(2.0F);
            Vec3 velocity = player.getDeltaMovement();
            if (velocity.y > 0.0D && accessor.transformation$getClientSideTouchedGround()
                    && !player.isSilent()) {
                player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                        SoundEvents.GUARDIAN_FLOP, player.getSoundSource(), 1.0F, 1.0F, false);
            }
            accessor.transformation$setClientSideTouchedGround(
                    velocity.y < 0.0D
                            && player.level().loadedAndEntityCanStandOn(player.blockPosition().below(), player));
        } else if (moving) {
            float speed = accessor.transformation$getClientSideTailAnimationSpeed();
            accessor.transformation$setClientSideTailAnimationSpeed(
                    speed < 0.5F ? 4.0F : speed + (0.5F - speed) * 0.1F);
        } else {
            float speed = accessor.transformation$getClientSideTailAnimationSpeed();
            accessor.transformation$setClientSideTailAnimationSpeed(speed + (0.125F - speed) * 0.2F);
        }
        accessor.transformation$setClientSideTailAnimation(
                accessor.transformation$getClientSideTailAnimation()
                        + accessor.transformation$getClientSideTailAnimationSpeed());

        accessor.transformation$setClientSideSpikesAnimationO(accessor.transformation$getClientSideSpikesAnimation());
        if (!inWaterOrBubble) {
            accessor.transformation$setClientSideSpikesAnimation(guardian.getRandom().nextFloat());
        } else if (moving) {
            float spikes = accessor.transformation$getClientSideSpikesAnimation();
            accessor.transformation$setClientSideSpikesAnimation(spikes + (0.0F - spikes) * 0.25F);
        } else {
            float spikes = accessor.transformation$getClientSideSpikesAnimation();
            accessor.transformation$setClientSideSpikesAnimation(spikes + (1.0F - spikes) * 0.06F);
        }

        if (moving && inWater) {
            Vec3 view = player.getViewVector(0.0F);
            for (int i = 0; i < 2; i++) {
                player.level().addParticle(ParticleTypes.BUBBLE,
                        player.getRandomX(0.5D) - view.x * 1.5D,
                        player.getRandomY() - view.y * 1.5D,
                        player.getRandomZ(0.5D) - view.z * 1.5D,
                        0.0D, 0.0D, 0.0D);
            }
        }
        tickGuardianHop(player);
    }

    /**
     * 按原版守卫者陆地起跳重力推进视觉蹦跶状态。
     * <p>
     * onGround 时给竖直 +0.5 与随机水平抖动，随后每 tick 受 0.08 重力下落；
     * 只作用在假实体视觉偏移上。
     *
     * @param player 对应的玩家
     */
    private static void tickGuardianHop(Player player) {
        int id = player.getId();
        GuardianHop hop = GUARDIAN_HOPS.getOrDefault(id, GuardianHop.IDLE);
        boolean landHop = player.onGround() && !player.isInWaterOrBubble()
                && !player.isSpectator() && !player.getAbilities().flying;
        if (!landHop && hop.y() <= 0.0D && hop.velocityY() <= 0.0D) {
            GUARDIAN_HOPS.remove(id);
            return;
        }
        double y = hop.y();
        double vy = hop.velocityY();
        double ox = hop.offsetX();
        double oz = hop.offsetZ();
        float yaw = hop.yawOffset();
        if (landHop && y <= 0.0D && vy <= 0.0D) {
            float angle = player.getRandom().nextFloat() * Mth.TWO_PI;
            vy = GUARDIAN_HOP_UP;
            ox = Mth.clamp(ox + Math.cos(angle) * 0.06D, -GUARDIAN_HOP_DRIFT, GUARDIAN_HOP_DRIFT);
            oz = Mth.clamp(oz + Math.sin(angle) * 0.06D, -GUARDIAN_HOP_DRIFT, GUARDIAN_HOP_DRIFT);
            yaw = (player.getRandom().nextFloat() * 2.0F - 1.0F) * GUARDIAN_HOP_YAW;
        }
        vy -= 0.08D;
        y += vy;
        if (y <= 0.0D) {
            y = 0.0D;
            vy = 0.0D;
        }
        GUARDIAN_HOPS.put(id, new GuardianHop(y, hop.y(), vy,
                ox, ox, oz, oz, yaw * 0.9F));
    }

    /**
     * 把守卫者视觉蹦跶偏移应用到假实体上，在逐帧同步时调用。
     *
     * @param dummy  守卫者形变假实体
     * @param player 对应的玩家
     */
    public static void applyGuardianHop(LivingEntity dummy, Player player) {
        if (!(dummy instanceof Guardian)) {
            return;
        }
        GuardianHop hop = GUARDIAN_HOPS.get(player.getId());
        if (hop == null) {
            return;
        }
        float partialTick = net.minecraft.client.Minecraft.getInstance()
                .getTimer().getGameTimeDeltaPartialTick(false);
        double y = Mth.lerp(partialTick, hop.prevY(), hop.y());
        double ox = Mth.lerp(partialTick, hop.prevOffsetX(), hop.offsetX());
        double oz = Mth.lerp(partialTick, hop.prevOffsetZ(), hop.offsetZ());
        dummy.setPos(player.getX() + ox, player.getY() + y, player.getZ() + oz);
        dummy.xo = player.xo + ox;
        dummy.yo = player.yo;
        dummy.zo = player.zo + oz;
        dummy.yRotO += hop.yawOffset();
        dummy.yBodyRotO += hop.yawOffset();
        dummy.yHeadRotO += hop.yawOffset();
        dummy.setYRot(dummy.getYRot() + hop.yawOffset());
        dummy.yBodyRot += hop.yawOffset();
        dummy.yHeadRot += hop.yawOffset();
    }

    /**
     * 按原版 Illusioner.aiStep 客户端分支驱动本体假实体的 4 份可见分身。
     * <p>
     * 本体隐身后由 IllusionerRenderer 在 4 个随机偏移处各画一遍模型；
     * 偏移每 60 秒或受伤时重排并缓动过渡，同时放云雾粒子与镜像移动音效。
     *
     * @param illusioner 幻术师形变假实体
     * @param player     对应的玩家
     */
    private static void tickIllusionerClones(Illusioner illusioner, Player player) {
        ClientPayloadHandlers.IllusionState state =
                ClientPayloadHandlers.illusionState(player.getId(), player.tickCount);
        if (state == null) {
            ILLUSION_SHUFFLED.remove(player.getId());
            illusioner.setInvisible(false);
            ((IllusionerIllusionAccessor) illusioner).transformation$setClientSideIllusionTicks(0);
            return;
        }
        illusioner.setInvisible(true);
        IllusionerIllusionAccessor accessor = (IllusionerIllusionAccessor) illusioner;
        Vec3[][] offsets = accessor.transformation$getClientSideIllusionOffsets();
        int transition = accessor.transformation$getClientSideIllusionTicks();
        if (transition > 0) {
            transition--;
        }
        boolean justCast = ILLUSION_SHUFFLED.add(player.getId());
        if (justCast || player.hurtTime == 1 || player.tickCount % 1200 == 0) {
            transition = 3;
            for (int i = 0; i < offsets[1].length; i++) {
                offsets[0][i] = offsets[1][i];
                offsets[1][i] = new Vec3(
                        (player.getRandom().nextInt(13) - 6) * 0.5D,
                        Math.max(0, player.getRandom().nextInt(6) - 4),
                        (player.getRandom().nextInt(13) - 6) * 0.5D);
            }
            for (int i = 0; i < 16; i++) {
                player.level().addParticle(ParticleTypes.CLOUD,
                        player.getRandomX(0.5D), player.getRandomY(), player.getZ(),
                        0.0D, 0.0D, 0.0D);
            }
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ILLUSIONER_MIRROR_MOVE, player.getSoundSource(), 1.0F, 1.0F, false);
        } else if (player.hurtTime == player.hurtDuration - 1) {
            transition = 3;
            for (int i = 0; i < offsets[1].length; i++) {
                offsets[0][i] = offsets[1][i];
                offsets[1][i] = Vec3.ZERO;
            }
        }
        accessor.transformation$setClientSideIllusionTicks(transition);
    }

    /**
     * 同步犰狳假实体的蜷缩状态。
     * <p>
     * 玩家潜行时切到 SCARED 并播放蜷缩动画与音效，松开后切回 IDLE 并播放展开动画；
     * 动画状态手工启停。
     *
     * @param armadillo 犰狳形变假实体
     * @param player    对应的玩家
     */
    private static void tickArmadilloShell(Armadillo armadillo, Player player) {
        boolean curled = player.isShiftKeyDown();
        Armadillo.ArmadilloState state = armadillo.getState();
        if (curled) {
            if (state != Armadillo.ArmadilloState.SCARED) {
                armadillo.switchToState(Armadillo.ArmadilloState.SCARED);
                armadillo.rollOutAnimationState.stop();
                armadillo.rollUpAnimationState.start(armadillo.tickCount);
                armadillo.peekAnimationState.stop();
                player.playSound(SoundEvents.ARMADILLO_ROLL, 1.0F, 1.0F);
            }
        } else if (state != Armadillo.ArmadilloState.IDLE) {
            armadillo.switchToState(Armadillo.ArmadilloState.IDLE);
            armadillo.rollUpAnimationState.stop();
            armadillo.peekAnimationState.stop();
            armadillo.rollOutAnimationState.start(armadillo.tickCount);
            player.playSound(SoundEvents.ARMADILLO_UNROLL_FINISH, 1.0F, 1.0F);
        }
    }

    /**
     * 推进鸡形变假实体的翅膀扇动状态。
     * <p>
     * 按玩家是否离地手工推进 flap 字段：离地加速扑腾，落地减速停下。
     *
     * @param chicken 鸡形变假实体
     * @param player  对应的玩家
     */
    private static void tickChickenWings(Chicken chicken, Player player) {
        chicken.oFlap = chicken.flap;
        chicken.oFlapSpeed = chicken.flapSpeed;
        boolean airborne = !player.onGround();
        chicken.flapSpeed += (airborne ? 4.0F : -1.0F) * 0.3F;
        chicken.flapSpeed = Mth.clamp(chicken.flapSpeed, 0.0F, 1.0F);
        if (airborne && chicken.flapping < 1.0F) {
            chicken.flapping = 1.0F;
        }
        chicken.flapping *= 0.9F;
        chicken.flap += chicken.flapping * 2.0F;
    }

    /**
     * 清空所有假实体条目。
     * <p>
     * 切换世界或卸载客户端资源时调用，下次 get 会重新创建。
     */
    public static void clear() {
        ENTRIES.clear();
        CAMEL_POSES.clear();
        ALLAY_DANCING.clear();
        PARROT_DANCING.clear();
        GOLEM_ATTACK_TICKS.clear();
        GUARDIAN_HOPS.clear();
        WITHER_YAWS.clear();
        ILLUSION_SHUFFLED.clear();
        JukeboxPlaybackTracker.clear();
    }
}
