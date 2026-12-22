package com.chinaex123.transformation.client.render;

import com.chinaex123.transformation.mixin.accessor.client.AllayHoldingAccessor;
import com.chinaex123.transformation.mixin.accessor.client.IronGolemAttackAccessor;
import net.minecraft.client.multiplayer.ClientLevel;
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
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 形变假实体管理。
 * <p>
 * 每个客户端玩家对应一个独立的假实体，用于第三人称与他人视角下把玩家渲染成形变后的生物。
 * 独立实例保证各自的行走动画状态互不污染，每客户端 tick 同步一次动画进度。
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

    /** 骆驼形变卧下/起立动画的起始刻与方向，按玩家实体 id 索引。 */
    private static final Map<Integer, CamelPose> CAMEL_POSES = new HashMap<>();

    /** 悦灵形变当前是否应跳舞的缓存，按玩家实体 id 索引，每 10 刻重查一次附近唱片机。 */
    private static final Map<Integer, Boolean> ALLAY_DANCING = new HashMap<>();

    /** 鹦鹉形变是否处于唱片机跳舞状态，按玩家 id 缓存，每 10 tick 刷新。 */
    private static final Map<Integer, Boolean> PARROT_DANCING = new HashMap<>();

    /** 铁傀儡形变挥拳动画计时器，按玩家实体 id 索引，值域为原版的 10→0。 */
    private static final Map<Integer, Integer> GOLEM_ATTACK_TICKS = new HashMap<>();

    /** 悦灵感知唱片机播放的最大距离，与原版 JUKEBOX_PLAY 游戏事件通知半径一致。 */
    private static final double ALLAY_JUKEBOX_RANGE = 10.0D;

    /** 青蛙腮部鼓动动画的周期：每 10 秒触发一次。 */
    private static final int FROG_CROAK_PERIOD = 200;

    /** 青蛙腮部鼓动动画的持续刻数，略短于原版 FROG_CROAK 的 3 秒。 */
    private static final int FROG_CROAK_TICKS = 60;

    /** 鱿鱼假实体触手推进速度，取原版随机速度区间的中间值。 */
    private static final float SQUID_TENTACLE_SPEED = 0.15F;

    /** 监守者嗅探动画 WARDEN_SNIFF 的单次时长，4.16 秒。 */
    private static final long WARDEN_SNIFF_MILLIS = 4160L;

    /** 嗅探兽长嗅探动画 SNIFFER_LONGSNIFF 的单次时长，1 秒。 */
    private static final long SNIFFER_SNIFF_MILLIS = 1000L;

    /**
     * 骆驼姿态计时。
     *
     * @param startTick 进入当前姿态时的假实体 tickCount
     * @param sitting   当前是否处于卧下姿态
     */
    private record CamelPose(long startTick, boolean sitting) {
    }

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
     * @return 是当前某个玩家的形变假实体返回 true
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
     *
     * @param level 当前客户端世界，按其中的实体 id 判断条目是否仍然有效
     */
    public static void prune(ClientLevel level) {
        Iterator<Map.Entry<Integer, Entry>> iterator = ENTRIES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, Entry> entry = iterator.next();
            Entity entity = level.getEntity(entry.getKey());
            if (!(entity instanceof Player player) || player.level() != level) {
                iterator.remove();
                CAMEL_POSES.remove(entry.getKey());
                ALLAY_DANCING.remove(entry.getKey());
                PARROT_DANCING.remove(entry.getKey());
                GOLEM_ATTACK_TICKS.remove(entry.getKey());
            }
        }
    }

    /**
     * 每客户端 tick 同步假实体的计时与行走动画。
     * <p>
     * 先清理失效条目，再按玩家的行走速度与计时推进对应的假实体；
     * 每个假实体每 tick 只推进一次，避免多视角重复调用导致动画加速。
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
     * 原版铁傀儡出拳时把 attackAnimationTick 设为 10，之后每 tick 递减到 0，
     * 模型按 10→0 的进度摆动右臂。玩家挥手只有约 6 tick，直接按 attackAnim 映射
     * 会把动作压缩一半且方向相反，这里在玩家开始挥手时启动独立的 10 tick 计时器，
     * 按原版步长递减，保证挥拳时长与节奏和原版一致。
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
     * 假实体不执行 Allay.tick，手持动画的两个插值字段需要按原版同样的步长手工推进；
     * 跳舞状态改用客户端本地标志，因为原版 setDancing 在客户端直接返回。
     * 唱片机扫描每 10 刻做一次，结果缓存到下次扫描，避免每帧遍历区块方块实体。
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
     * 只遍历玩家周围已加载区块的方块实体，比逐格扫描便宜；
     * 用 JukeboxSongPlayer.isPlaying 判定正在播放，而不是方块状态里是否插着唱片，
     * 这样唱片播完但唱片还在机器里时不会继续跳。
     *
     * @param player 对应的玩家
     * @return 范围内有唱片机正在播放返回 true
     */
    private static boolean isJukeboxPlayingNearby(Player player) {
        if (!(player.level() instanceof ClientLevel level)) {
            return false;
        }
        Vec3 center = player.position();
        // 优先用客户端收到的 1010/1011 level event 判定：已加载区块的唱片机不会同步 song 状态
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
     * 鹦鹉与鸡一样用 flap 系列字段驱动翅膀，假实体不会执行 aiStep，
     * 这里按玩家是否离地手工推进，使 ParrotRenderer 的插值能带动翅膀扇动。
     *
     * @param parrot 鹦鹉形变假实体
     * @param player 对应的玩家
     */
    private static void tickParrotWings(Parrot parrot, Player player) {
        // 唱片机开始播放时跳舞：复用悦灵的 10 格播放检测，每 10 tick 刷新一次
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
     * BatModel 用 AnimationState 播放飞行与倒挂待机动画，假实体不会执行 tick，
     * 这里按玩家是否落地切换 resting 并手工启停两套动画。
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
     * 玩家潜行时先播 40 刻卧下动画再进入卧姿循环，松开后播 52 刻起立动画，
     * 与 CamelAnimation 里 CAMEL_SIT / CAMEL_STANDUP 的时长一致；
     * 假实体不会执行 tick，动画状态需要在这里手工启停，并补上卧下/起立音效。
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
     * 蹲下、旁观或创造飞行时不算，避免在空中或旁观视角里摆出坐姿、蜷缩等落地动作。
     *
     * @param player 对应的玩家
     * @return 可以播放潜行动作返回 true
     */
    private static boolean isSneakPose(Player player) {
        return player.isShiftKeyDown() && !player.isSpectator() && !player.getAbilities().flying;
    }

    /**
     * 同步驯服动物形变假实体的坐姿。
     * <p>
     * 狼、鹦鹉的模型都按 isInSittingPose 切换坐姿，玩家潜行时让假实体坐下并标记为听从指令，
     * 松开后恢复站立；原版由 AI 驱动坐姿，假实体不进入世界，需要在这里手工切换。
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
     * 玩家潜行时把假实体设为蹲伏，FoxModel 会收起前腿、压低身体并停止头部跟踪；
     * 松开后恢复普通站姿。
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
     * 推进鱿鱼形变假实体的触手与身体姿态，复刻原版 Squid.aiStep 的动画字段。
     * 假实体不跑 aiStep，字段停住会让 SquidRenderer 的 getBob 恒为 0，触手完全不动。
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
     * 玩家潜行时循环播放原版 WARDEN_SNIFF 动画（单次 4.16 秒，播完从头再来），
     * 松开潜行立即停止；假实体不执行 Warden 的 AI 与同步数据更新，需要手工启停动画状态。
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
     * 玩家潜行时循环播放原版 SNIFFER_LONGSNIFF 动画（单次 1 秒，播完从头再来），
     * 松开潜行立即停止；假实体不执行 Sniffer 的 AI 与同步数据更新，需要手工启停动画状态。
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
     * 玩家潜行时把假实体设为趴下，CatModel 按 lieDownAmount 系列字段把身体压低、尾巴卷起；
     * 这些过渡值原本在 Cat.tick 里按 isLying 递增/递减，假实体不执行 tick，
     * 这里按原版同样的步长手动推进，配合渲染时的 partialTick 插值平滑趴下与起身。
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
     * 玩家潜行时让假实体坐下，PandaModel 按 sitAmount 字段抬起身体与头部；
     * 该过渡值原本在 Panda.tick 里按 isSitting 递增/递减，假实体不执行 tick，
     * 这里按原版同样的步长手动推进，配合渲染插值平滑切换坐姿。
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
     * 玩家潜行时让假实体站立，PolarBearModel 按站立动画比例抬起前腿；
     * 该过渡值原本在 PolarBear.tick 的客户端分支里递增/递减，假实体不执行 tick，
     * 这里按原版同样的步长手动推进，配合渲染插值平滑起立与放下。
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
     * 玩家潜行时把假实体的 peek 目标设为 100（壳完全合上），松开后设回 0（壳打开）；
     * 开合插值字段原本在 Shulker.tick 的 updatePeekAmount 里按 0.05 每刻逼近目标，
     * 假实体不执行 tick，这里按原版同样的步长手动推进，配合渲染插值平滑开合。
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
     * 同步犰狳假实体的蜷缩状态。
     * <p>
     * 玩家潜行时把假实体切换到 SCARED 状态并播放蜷缩动画与音效，
     * 模型随之显示蜷缩的壳；松开潜行后切回 IDLE 并播放展开动画。
     * 假实体不会执行 tick，动画状态需要在这里手工启停。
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
     * 假实体不进入世界也不会执行 aiStep，这里按玩家是否离地手工推进原版 Chicken 的
     * flap 相关字段：离地时翅膀扇动加速并持续扑腾，落地后减速停下；
     * 配合 ChickenRenderer 的插值，下落时左右翅膀会持续摆动。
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
        JukeboxPlaybackTracker.clear();
    }
}
