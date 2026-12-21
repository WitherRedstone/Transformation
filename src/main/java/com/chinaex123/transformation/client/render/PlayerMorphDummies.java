package com.chinaex123.transformation.client.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.player.Player;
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
            float speed = player.walkAnimation.speed();
            dummy.walkAnimation.setSpeed(speed);
            dummy.walkAnimation.update(speed, 1.0F);
            if (dummy instanceof Chicken chicken) {
                tickChickenWings(chicken, player);
            }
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
    }
}
