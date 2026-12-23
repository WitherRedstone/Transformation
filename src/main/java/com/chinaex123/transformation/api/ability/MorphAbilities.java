package com.chinaex123.transformation.api.ability;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.api.MorphDefinition;
import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.init.MODBlockTags;
import com.chinaex123.transformation.network.S2CBeamPayload;
import com.chinaex123.transformation.network.S2CGoatStatePayload;
import com.chinaex123.transformation.network.S2CIllusionPayload;
import com.chinaex123.transformation.network.S2CSniffPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.InstrumentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * 形变生物技能注册表。
 * <p>
 * 技能优先按形变 JSON 里的 ability 字段解析：ability 写技能 id 或对象（type、cooldown_ticks、params），
 * 内部按 id 找到登记的处理器，用参数创建技能并按配置的冷却执行。
 * 没有写 ability 字段的旧数据包仍按生物实体类型回退到旧登记表，
 * 其他模组既可以通过 registerHandler 追加可被 JSON 调用的技能 id，也可以继续用 register 按生物类型登记。
 * 通过处理器与旧类型映射双轨登记，并结合显式关闭、未知 id 与参数不可用等边界情况决定是否产出技能。
 * 技能只在服务端调用，冷却由 MorphApi 统一记录。
 */
public final class MorphAbilities {

    /** 技能 id 到处理器的映射，对应 JSON ability.type，同 id 重复注册时后注册的覆盖先前的。 */
    private static final Map<String, AbilityHandler> HANDLERS = new ConcurrentHashMap<>();
    /** 生物类型到技能的旧映射，供未写 ability 字段的定义回退与他人按类型登记。 */
    private static final Map<EntityType<?>, MorphAbility> TYPE_ABILITIES = new ConcurrentHashMap<>();
    /** 已经提示过的未知技能 id、效果 id 与物品 id，避免同一份错误配置反复刷日志。 */
    private static final Set<String> WARNED_UNKNOWN_IDS = ConcurrentHashMap.newKeySet();
    /** 玩家 uuid 到当前山羊冲撞状态的映射，仅服务端运行期使用。 */
    private static final Map<UUID, GoatCharge> GOAT_CHARGES = new ConcurrentHashMap<>();
    /** 玩家 uuid 到当前剩余山羊角数量的映射，仅服务端运行期使用。 */
    private static final Map<UUID, Integer> GOAT_HORNS = new ConcurrentHashMap<>();
    /** 玩家 uuid 到嗅探挖掘完成刻的映射，仅服务端运行期使用。 */
    private static final Map<UUID, Long> SNIFF_DIGS = new ConcurrentHashMap<>();
    /** 玩家 uuid 到远古守卫者激光状态的映射，仅服务端运行期使用。 */
    private static final Map<UUID, ElderBeam> ELDER_BEAMS = new ConcurrentHashMap<>();
    /** 玩家 uuid 到烈焰人逐颗连发状态的映射，仅服务端运行期使用。 */
    private static final Map<UUID, BlazeVolley> BLAZE_VOLLEYS = new ConcurrentHashMap<>();

    /** 远古守卫者激光运行期状态，记录目标实体 id、起止刻、上次结算刻、递增伤害与命中次数。 */
    private record ElderBeam(int targetId, long startTick, long endTick, long lastHitTick,
                             float damageStep, int hitCount) {
    }

    /** 烈焰人逐颗连发运行期状态：下次发射刻、每颗间隔刻、剩余火球数。 */
    private record BlazeVolley(long nextShotTick, int intervalTicks, int remaining) {
    }

    /**
     * 玩家实体 id 到嗅探开始刻的映射，服务端与客户端各自维护，供 travel 注入锁住移动。
     * <p>
     * 服务端写 gameTime、客户端写本地 tickCount，读取时按当前所在端取对应时间基准；
     * 超过 SNIFF_DIG_TICKS 自动失效，避免漏清理后永久锁死移动。
     */
    private static final Map<Integer, Long> SNIFFING_PLAYERS = new ConcurrentHashMap<>();

    /**
     * 客户端收到嗅探同步包时登记本地开始刻。
     *
     * @param playerId   玩家实体 id
     * @param clientTick 客户端本地开始刻
     */
    public static void markClientSniff(int playerId, long clientTick) {
        SNIFFING_PLAYERS.put(playerId, clientTick);
    }

    /**
     * 判断玩家当前是否处于嗅探动画中，服务端与客户端均可调用。
     * <p>
     * 先按当前所在端取时间基准，服务端用 gameTime、客户端用 tickCount，
     * 再判断与开始刻之差是否小于 SNIFF_DIG_TICKS。
     *
     * @param player 玩家
     * @return 处于嗅探动画中返回 true，否则返回 false
     */
    public static boolean isSniffing(Player player) {
        Long start = SNIFFING_PLAYERS.get(player.getId());
        if (start == null) {
            return false;
        }
        long now = player.level().isClientSide() ? player.tickCount : player.level().getGameTime();
        return now - start < MorphTraits.SNIFF_DIG_TICKS;
    }

    /** 山羊冲撞的默认持续刻数，20 刻约 1 秒。 */
    private static final int GOAT_CHARGE_TICKS = 20;
    /** 山羊冲撞的默认速度，单位为格/刻。 */
    private static final float GOAT_CHARGE_SPEED = 1.2F;
    /** 山羊冲撞的射线探测距离。 */
    private static final double GOAT_CHARGE_REACH = 1.4D;
    /** 烈焰人蓄力刻数。 */
    private static final int BLAZE_CHARGE_TICKS = 60;
    /** 烈焰人逐颗发射间隔。 */
    private static final int BLAZE_SHOT_INTERVAL_TICKS = 6;
    /** 烈焰人技能默认冷却。 */
    private static final int BLAZE_COOLDOWN_TICKS = 180;

    /** 一次冲撞的运行期状态，记录结束刻、伤害、速度、方向、已命中实体与掉角标记。 */
    private static final class GoatCharge {
        private long until;
        private float damage;
        private float speed;
        private Vec3 direction = Vec3.ZERO;
        private final Set<UUID> hitEntities = new HashSet<>();
        private boolean hornDropped;
    }

    static {
        registerDefaults();
    }

    private MorphAbilities() {
    }

    /**
     * 注册一个可被 JSON 调用的技能处理器。
     * <p>
     * 其他模组在初始化阶段调用后，数据包里的 ability 就能写这个 id，
     * 同 id 重复注册时后注册的覆盖先前的；id 为 null 或空白、handler 为 null 时忽略。
     *
     * @param id      技能 id，对应 JSON ability.type 或字符串写法
     * @param handler 技能处理器，接收 params 并返回技能实现
     */
    public static void registerHandler(String id, AbilityHandler handler) {
        if (id != null && !id.isBlank() && handler != null) {
            HANDLERS.put(id, handler);
        }
    }

    /**
     * 为指定生物类型登记默认技能。
     * <p>
     * 仅在形变定义没有写 ability 字段时生效，同类型重复注册时后注册的覆盖先前的，
     * type 或 ability 为 null 时忽略。
     *
     * @param type    生物实体类型
     * @param ability 技能实现
     */
    public static void register(EntityType<?> type, MorphAbility ability) {
        if (type != null && ability != null) {
            TYPE_ABILITIES.put(type, ability);
        }
    }

    /**
     * 用简单技能实现为指定生物类型登记默认技能。
     * <p>
     * 把冷却时长与释放逻辑包装为 SimpleAbility 后转交 register 按类型登记。
     *
     * @param type          生物实体类型
     * @param cooldownTicks 冷却时长，单位为游戏刻
     * @param action        释放逻辑，返回是否成功释放
     */
    public static void registerSimple(EntityType<?> type, int cooldownTicks, Predicate<ServerPlayer> action) {
        register(type, new SimpleAbility(cooldownTicks, action));
    }

    /**
     * 按形变定义解析技能。
     * <p>
     * 定义里写了 ability 时按技能 id 找处理器并套用参数与冷却覆盖，
     * id 为 none 返回 null，id 未登记时打印一次警告并返回 null，
     * 处理器创建失败时也返回 null；
     * 没写 ability 时按定义里的生物类型回退到旧登记表。
     *
     * @param definition 形变定义，可为 null
     * @return 解析出的技能，没有可用技能时返回 null
     */
    @Nullable
    public static MorphAbility resolve(@Nullable MorphDefinition definition) {
        if (definition == null) {
            return null;
        }
        if (definition.ability().isPresent()) {
            AbilitySpec spec = definition.ability().get();
            if (spec.isDisabled()) {
                return null;
            }
            AbilityHandler handler = HANDLERS.get(spec.id());
            if (handler == null) {
                warnUnknown(spec.id());
                return null;
            }
            MorphAbility base = handler.create(new AbilityParams(spec.params(), spec.effects()));
            if (base == null) {
                return null;
            }
            if (spec.cooldownTicks().isPresent()) {
                return new FixedCooldownAbility(base, Math.max(0, spec.cooldownTicks().get()));
            }
            return base;
        }
        return get(definition.entityType());
    }

    /**
     * 判断该形变定义是否有可用技能。
     * <p>
     * 只做存在性判断，不创建技能实例，供界面提示与外部查询使用；
     * 写了 ability 时检查 id 是否关闭且已登记，没写时按生物类型回退查询。
     *
     * @param definition 形变定义，可为 null
     * @return 有可用技能返回 true，否则返回 false
     */
    public static boolean has(@Nullable MorphDefinition definition) {
        if (definition == null) {
            return false;
        }
        if (definition.ability().isPresent()) {
            AbilitySpec spec = definition.ability().get();
            return !spec.isDisabled() && HANDLERS.containsKey(spec.id());
        }
        return has(definition.entityType());
    }

    /**
     * 取生物类型在旧登记表里对应的技能。
     *
     * @param type 生物实体类型，可为 null
     * @return 对应技能，没有登记时返回 null
     */
    @Nullable
    public static MorphAbility get(@Nullable EntityType<?> type) {
        return type == null ? null : TYPE_ABILITIES.get(type);
    }

    /**
     * 判断该生物类型在旧登记表里是否登记了技能。
     *
     * @param type 生物实体类型，可为 null
     * @return 登记了技能返回 true，否则返回 false
     */
    public static boolean has(@Nullable EntityType<?> type) {
        return type != null && TYPE_ABILITIES.containsKey(type);
    }

    /**
     * 获取旧登记表里所有拥有默认技能的生物类型，供外部查询。
     *
     * @return 不可修改的生物类型集合
     */
    public static Set<EntityType<?>> supportedTypes() {
        return Set.copyOf(TYPE_ABILITIES.keySet());
    }

    /**
     * 获取所有可被 JSON 调用的技能 id。
     *
     * @return 不可修改的技能 id 集合
     */
    public static Set<String> supportedAbilityIds() {
        return Set.copyOf(HANDLERS.keySet());
    }

    /**
     * 记录并打印一次未知技能 id 的警告。
     * <p>
     * 通过 WARNED_UNKNOWN_IDS 去重，同一 id 只打印一次。
     *
     * @param id 未登记的技能 id
     */
    private static void warnUnknown(String id) {
        if (WARNED_UNKNOWN_IDS.add(id)) {
            Transformation.LOGGER.warn("Unknown morph ability '{}' ignored (available: {})", id, supportedAbilityIds());
        }
    }

    /**
     * 注册模组内置技能处理器与旧类型默认技能。
     * <p>
     * 先按技能 id 登记所有可被 JSON 调用的处理器，
     * 再为没有在 JSON 里写 ability 的生物按类型回退到旧登记表。
     */
    private static void registerDefaults() {
        registerHandler("creeper_explode", params -> new SimpleAbility(200,
                player -> creeperExplode(player, params.getFloat("power", 3.0F), params.getBoolean("fire", false),
                        params.getBoolean("break_blocks", true))));
        registerHandler("enderman_teleport", params -> new SimpleAbility(40,
                player -> endermanTeleport(player, params.getDouble("range", 32.0D))));
        registerHandler("endermite_teleport", params -> new SimpleAbility(80,
                player -> endermiteTeleport(player, params.getDouble("range", 8.0D),
                        params.getDouble("vertical_range", 8.0D), params.getInt("attempts", 16))));
        registerHandler("blaze_fireball", params -> new SimpleAbility(BLAZE_COOLDOWN_TICKS,
                player -> blazeShoot(player, params.getInt("min_count", 3), params.getInt("max_count", 5),
                        params.getInt("charge_ticks", BLAZE_CHARGE_TICKS),
                        params.getInt("fire_interval_ticks", BLAZE_SHOT_INTERVAL_TICKS))));
        registerHandler("shoot_arrow", params -> new SimpleAbility(20, MorphAbilities::shootArrow));
        registerHandler("shoot_wind_charge", params -> new SimpleAbility(40, MorphAbilities::shootWindCharge));
        registerHandler("elder_guardian_beam", params -> new SimpleAbility(200,
                player -> elderGuardianBeam(player, params.getInt("duration_ticks", MorphTraits.ELDER_BEAM_TICKS),
                        params.getFloat("damage_step", MorphTraits.ELDER_BEAM_DAMAGE_STEP))));
        registerHandler("guardian_beam", params -> new SimpleAbility(200,
                player -> elderGuardianBeam(player, params.getInt("duration_ticks", MorphTraits.GUARDIAN_BEAM_TICKS),
                        params.getFloat("damage_step", MorphTraits.GUARDIAN_BEAM_DAMAGE_STEP))));
        registerHandler("illusioner_clones", params -> new SimpleAbility(400,
                player -> illusionerClones(player, params.getInt("count", MorphTraits.ILLUSIONER_CLONE_COUNT),
                        params.getInt("duration_ticks", MorphTraits.ILLUSIONER_CLONE_TICKS))));
        registerHandler("shulker_bullet", params -> new SimpleAbility(40, MorphAbilities::shulkerBullet));
        registerHandler("wither_skull", params -> new SimpleAbility(40, MorphAbilities::witherSkull));
        registerHandler("dragon_fireball", params -> new SimpleAbility(200, MorphAbilities::dragonFireball));
        registerHandler("ghast_fireball", params -> new SimpleAbility(60,
                player -> ghastShoot(player, params.getInt("explosion_power", 1))));
        registerHandler("evoker_fangs", params -> new SimpleAbility(100,
                player -> evokerFangs(player, params.getInt("count", 8))));
        registerHandler("witch_potion", params -> new SimpleAbility(60,
                player -> witchPotion(player, params.getFloat("speed", 0.75F))));
        registerHandler("snowball_volley", params -> new SimpleAbility(30,
                player -> snowGolemVolley(player, params.getInt("count", 10), params.getFloat("spread", 10.0F),
                        params.getFloat("speed", 1.5F))));
        registerHandler("llama_spit", params -> new SimpleAbility(40,
                player -> llamaSpit(player, params.getFloat("speed", 1.5F))));
        registerHandler("sonic_boom", params -> new SimpleAbility(200,
                player -> wardenSonicBoom(player, params.getDouble("range", 15.0D),
                        params.getFloat("damage", 10.0F), params.getDouble("knockback", 2.0D))));
        registerHandler("cow_milk", params -> new SimpleAbility(100,
                player -> cowMilk(player, params.getInt("hunger_ticks", 200))));
        registerHandler("mooshroom_stew", params -> new SimpleAbility(100,
                player -> mooshroomStew(player, params.getInt("hunger_ticks", 200))));
        registerHandler("damage_ray", params -> new SimpleAbility(40,
                player -> damageRay(player, params.getDouble("range", 15.0D), params.getFloat("damage", 8.0F),
                        params.getDouble("knockback", 0.5D), params.getBoolean("bypass_armor", false))));
        registerHandler("damage_area", params -> new SimpleAbility(60,
                player -> damageArea(player, params.getDouble("radius", 4.0D), params.getFloat("damage", 6.0F),
                        params.getDouble("knockback", 0.5D), params.getBoolean("bypass_armor", false))));
        registerHandler("apply_effects", params -> new SimpleAbility(200,
                player -> applyEffects(player, params)));
        registerHandler("give_item", params -> new SimpleAbility(200,
                player -> giveItem(player, params)));
        registerHandler("drop_item", params -> new SimpleAbility(200,
                player -> dropItem(player, params)));
        registerHandler("goat_charge", params -> new SimpleAbility(200,
                player -> goatCharge(player, params.getInt("duration_ticks", GOAT_CHARGE_TICKS),
                        params.getFloat("speed", GOAT_CHARGE_SPEED))));
        registerHandler("shear_wool", params -> new SimpleAbility(7200,
                player -> shearWool(player, params.getInt("count", 1))));
        registerHandler("sniff_dig", params -> new SimpleAbility(7200,
                player -> sniffDig(player)));

        TYPE_ABILITIES.put(EntityType.CREEPER, new SimpleAbility(200, MorphAbilities::creeperExplode));
        TYPE_ABILITIES.put(EntityType.ENDERMAN, new SimpleAbility(40, MorphAbilities::endermanTeleport));
        TYPE_ABILITIES.put(EntityType.ENDERMITE, new SimpleAbility(80, MorphAbilities::endermiteTeleport));
        TYPE_ABILITIES.put(EntityType.BLAZE, new SimpleAbility(BLAZE_COOLDOWN_TICKS,
                player -> blazeShoot(player, 3, 5, BLAZE_CHARGE_TICKS, BLAZE_SHOT_INTERVAL_TICKS)));
        TYPE_ABILITIES.put(EntityType.GUARDIAN, new SimpleAbility(200,
                player -> elderGuardianBeam(player, MorphTraits.GUARDIAN_BEAM_TICKS, MorphTraits.GUARDIAN_BEAM_DAMAGE_STEP)));
        TYPE_ABILITIES.put(EntityType.ILLUSIONER, new SimpleAbility(400,
                player -> illusionerClones(player, MorphTraits.ILLUSIONER_CLONE_COUNT, MorphTraits.ILLUSIONER_CLONE_TICKS)));
        TYPE_ABILITIES.put(EntityType.SHULKER, new SimpleAbility(40, MorphAbilities::shulkerBullet));
        TYPE_ABILITIES.put(EntityType.WITHER, new SimpleAbility(40, MorphAbilities::witherSkull));
        TYPE_ABILITIES.put(EntityType.ENDER_DRAGON, new SimpleAbility(200, MorphAbilities::dragonFireball));
        TYPE_ABILITIES.put(EntityType.GHAST, new SimpleAbility(60, MorphAbilities::ghastShoot));
        TYPE_ABILITIES.put(EntityType.EVOKER, new SimpleAbility(100, MorphAbilities::evokerFangs));
        TYPE_ABILITIES.put(EntityType.WITCH, new SimpleAbility(60, MorphAbilities::witchPotion));
        TYPE_ABILITIES.put(EntityType.SNOW_GOLEM, new SimpleAbility(30, MorphAbilities::snowGolemVolley));
        TYPE_ABILITIES.put(EntityType.LLAMA, new SimpleAbility(40, MorphAbilities::llamaSpit));
        TYPE_ABILITIES.put(EntityType.TRADER_LLAMA, new SimpleAbility(40, MorphAbilities::llamaSpit));
        TYPE_ABILITIES.put(EntityType.WARDEN, new SimpleAbility(200, MorphAbilities::wardenSonicBoom));
        TYPE_ABILITIES.put(EntityType.COW, new SimpleAbility(100, MorphAbilities::cowMilk));
        TYPE_ABILITIES.put(EntityType.MOOSHROOM, new SimpleAbility(100, player -> mooshroomStew(player, 200)));
        TYPE_ABILITIES.put(EntityType.SHEEP, new SimpleAbility(7200, player -> shearWool(player, 1)));
        TYPE_ABILITIES.put(EntityType.SNIFFER, new SimpleAbility(7200, MorphAbilities::sniffDig));
    }

    /**
     * 山羊技能：向前冲撞，伤害取手持物品的主手攻击伤害。
     * <p>
     * 先取视线的水平分量，视线过于竖直时回退到朝向角计算方向，
     * 再按持续刻数、伤害与速度登记冲撞状态并播放预备音效。
     *
     * @param player        释放技能的玩家
     * @param durationTicks 冲撞持续刻数
     * @param speed         冲撞速度，单位为格/刻
     * @return 冲撞开始返回 true
     */
    private static boolean goatCharge(ServerPlayer player, int durationTicks, float speed) {
        Vec3 look = player.getLookAngle();
        Vec3 direction = new Vec3(look.x, 0.0D, look.z);
        if (direction.lengthSqr() < 1.0E-6D) {
            float yaw = (float) Math.toRadians(player.getYRot());
            direction = new Vec3(Mth.sin(yaw), 0.0D, -Mth.cos(yaw));
        }
        GoatCharge charge = new GoatCharge();
        charge.until = player.serverLevel().getGameTime() + Math.max(1, durationTicks);
        charge.damage = heldAttackDamage(player);
        charge.speed = Math.max(0.1F, speed);
        charge.direction = direction.normalize();
        GOAT_CHARGES.put(player.getUUID(), charge);
        playAt(player.serverLevel(), player, isScreamingGoat(player)
                ? SoundEvents.GOAT_SCREAMING_PREPARE_RAM : SoundEvents.GOAT_PREPARE_RAM, 1.0F, 1.0F);
        return true;
    }

    /**
     * 每 tick 推进山羊冲撞，检测实体命中与方块碰撞。
     * <p>
     * 玩家死亡或到达结束刻时清理冲撞状态；
     * 冲撞期间先按方向设置速度，再对命中范围内的生物各结算一次伤害，
     * 撞到方块时若命中山羊角可破坏标签则掉一只角并结束冲撞。
     *
     * @param player 正在冲撞的服务端玩家
     */
    public static void tickGoatCharge(ServerPlayer player) {
        GoatCharge charge = GOAT_CHARGES.get(player.getUUID());
        if (charge == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!player.isAlive() || level.getGameTime() >= charge.until) {
            GOAT_CHARGES.remove(player.getUUID());
            return;
        }

        player.setDeltaMovement(charge.direction.scale(charge.speed));
        player.hurtMarked = true;

        AABB hitBox = player.getBoundingBox().expandTowards(charge.direction.scale(GOAT_CHARGE_REACH)).inflate(0.6D);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, hitBox,
                entity -> entity != player && !charge.hitEntities.contains(entity.getUUID()))) {
            target.hurt(player.damageSources().playerAttack(player), charge.damage);
            charge.hitEntities.add(target.getUUID());
        }

        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(charge.direction.scale(GOAT_CHARGE_REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            if (level.getBlockState(hit.getBlockPos()).is(MODBlockTags.GOAT_HORN_BLOCKS)) {
                dropGoatHorn(player, charge);
            }
            GOAT_CHARGES.remove(player.getUUID());
        }
    }

    /**
     * 计算手持物品的主手攻击伤害，空手按原版基础 1 点计算。
     * <p>
     * 累加主手物品上 ATTACK_DAMAGE 属性的 ADD_VALUE 修正值，结果不小于 0。
     *
     * @param player 玩家
     * @return 冲撞伤害
     */
    private static float heldAttackDamage(ServerPlayer player) {
        double damage = 1.0D;
        ItemStack stack = player.getMainHandItem();
        if (!stack.isEmpty()) {
            double[] bonus = {0.0D};
            stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
                if (Attributes.ATTACK_DAMAGE.equals(attribute)
                        && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                    bonus[0] += modifier.amount();
                }
            });
            damage += bonus[0];
        }
        return (float) Math.max(0.0D, damage);
    }

    /**
     * 冲撞到指定方块时掉一只角，并同步剩余角数给客户端渲染。
     * <p>
     * 同一次冲撞只掉一只角，剩余角数为 0 时不再掉落；
     * 按是否为尖叫山羊选择对应的号角标签与破碎音效。
     *
     * @param player 玩家
     * @param charge 当前冲撞状态
     */
    private static void dropGoatHorn(ServerPlayer player, GoatCharge charge) {
        if (charge.hornDropped) {
            return;
        }
        charge.hornDropped = true;
        int horns = GOAT_HORNS.getOrDefault(player.getUUID(), initialGoatHorns(player));
        if (horns <= 0) {
            return;
        }
        horns--;
        GOAT_HORNS.put(player.getUUID(), horns);

        TagKey<net.minecraft.world.item.Instrument> tag = isScreamingGoat(player)
                ? InstrumentTags.SCREAMING_GOAT_HORNS
                : InstrumentTags.REGULAR_GOAT_HORNS;
        HolderSet<net.minecraft.world.item.Instrument> instruments =
                BuiltInRegistries.INSTRUMENT.getOrCreateTag(tag);
        ItemStack horn = InstrumentItem.create(Items.GOAT_HORN,
                instruments.getRandomElement(RandomSource.create(player.getUUID().hashCode())).get());
        player.spawnAtLocation(horn);
        playAt(player.serverLevel(), player, isScreamingGoat(player)
                ? SoundEvents.GOAT_SCREAMING_HORN_BREAK : SoundEvents.GOAT_HORN_BREAK, 1.0F, 1.0F);
        syncGoatHorns(player, horns);
    }

    /**
     * 按当前形变变体计算初始角数。没写角字段的变体按双角算。
     *
     * @param player 玩家
     * @return 初始角数，0~2
     */
    private static int initialGoatHorns(ServerPlayer player) {
        CompoundTag variant = currentVariant(player);
        if (variant != null && (variant.contains("HasLeftHorn") || variant.contains("HasRightHorn"))) {
            int horns = 0;
            if (variant.getBoolean("HasLeftHorn")) {
                horns++;
            }
            if (variant.getBoolean("HasRightHorn")) {
                horns++;
            }
            return horns;
        }
        return 2;
    }

    /** 判断当前形变是否为尖叫山羊变体。 */
    private static boolean isScreamingGoat(ServerPlayer player) {
        CompoundTag variant = currentVariant(player);
        return variant != null && variant.getBoolean("IsScreamingGoat");
    }

    /** 取当前形变定义的变体 NBT。 */
    @Nullable
    private static CompoundTag currentVariant(ServerPlayer player) {
        return MorphApi.currentDefinition(player).map(MorphDefinition::variantTag).orElse(null);
    }

    /**
     * 形变切换或重新登录时重置山羊冲撞与角数，并同步给客户端。
     * <p>
     * 先清理全部技能运行期状态，再只清幻术师技能给的隐身，避免误清药水等其他来源的隐身，
     * 最后按初始变体同步角数。
     *
     * @param player 玩家
     */
    public static void resetGoatState(ServerPlayer player) {
        clearCombatState(player);
        if (MorphTraits.currentType(player) == EntityType.ILLUSIONER) {
            player.removeEffect(MobEffects.INVISIBILITY);
        }
        syncGoatHorns(player, initialGoatHorns(player));
    }

    /**
     * 清理玩家全部技能运行期状态并广播停止包，供形变切换、死亡与服务端停止前调用。
     * <p>
     * 先移除冲撞、嗅探、激光与连发等运行期记录，
     * 再向附近玩家广播激光与幻术停止包。
     *
     * @param player 服务端玩家
     */
    public static void clearCombatState(ServerPlayer player) {
        GOAT_CHARGES.remove(player.getUUID());
        SNIFF_DIGS.remove(player.getUUID());
        SNIFFING_PLAYERS.remove(player.getId());
        ELDER_BEAMS.remove(player.getUUID());
        BLAZE_VOLLEYS.remove(player.getUUID());
        ServerLevel level = player.serverLevel();
        PacketDistributor.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(),
                64.0D, new S2CBeamPayload(player.getId(), 0, 0));
        PacketDistributor.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(),
                64.0D, new S2CIllusionPayload(player.getId(), 0, 0));
    }

    /**
     * 把指定角数同步给客户端假实体渲染。
     * <p>
     * 先更新服务端记录的剩余角数，再向玩家发送角数同步包。
     *
     * @param player 玩家
     * @param horns  剩余角数
     */
    public static void syncGoatHorns(ServerPlayer player, int horns) {
        GOAT_HORNS.put(player.getUUID(), horns);
        PacketDistributor.sendToPlayer(player, new S2CGoatStatePayload(player.getId(), horns));
    }

    /** 服务端停止时清理运行期冲撞、角数、嗅探、激光与连发状态。 */
    public static void clearRuntimeState() {
        GOAT_CHARGES.clear();
        GOAT_HORNS.clear();
        SNIFF_DIGS.clear();
        SNIFFING_PLAYERS.clear();
        ELDER_BEAMS.clear();
        BLAZE_VOLLEYS.clear();
    }

    /**
     * 苦力怕技能，在脚下引发与苦力怕同款的爆炸。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean creeperExplode(ServerPlayer player) {
        return creeperExplode(player, 3.0F, false, true);
    }

    /**
     * 苦力怕技能，按参数引发与苦力怕同款的爆炸。
     * <p>
     * 与苦力怕一致使用生物爆炸交互：受 mobGriefing 规则和生物破坏事件控制是否破坏方块，
     * 破坏时方块正常掉落；break_blocks 为 false 时改为不破坏方块。
     * 伤害计算器排除释放者本人，自己不受伤也不被爆炸击退，其余生物与方块照常受影响。
     *
     * @param player      释放技能的玩家
     * @param power       爆炸威力
     * @param fire        是否生成火焰
     * @param breakBlocks 是否允许破坏方块
     * @return 始终成功
     */
    private static boolean creeperExplode(ServerPlayer player, float power, boolean fire, boolean breakBlocks) {
        ServerLevel level = player.serverLevel();
        Level.ExplosionInteraction interaction = breakBlocks
                ? Level.ExplosionInteraction.MOB
                : Level.ExplosionInteraction.NONE;
        ExplosionDamageCalculator calculator = new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return entity != player && super.shouldDamageEntity(explosion, entity);
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return entity == player ? 0.0F : super.getKnockbackMultiplier(entity);
            }
        };
        DamageSource damageSource = Explosion.getDefaultDamageSource(level, player);
        level.explode(player, damageSource, calculator,
                player.getX(), player.getY(), player.getZ(), power, fire, interaction);
        return true;
    }

    /**
     * 末影人技能，瞬移到视线指向的位置。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean endermanTeleport(ServerPlayer player) {
        return endermanTeleport(player, 32.0D);
    }

    /**
     * 末影人技能，瞬移到视线指向的位置，最远为给定距离。
     * <p>
     * 先按距离做射线拾取得到目标点，再沿目标点向玩家方向每 0.1 格寻找可容纳碰撞箱的安全位置，
     * 最多回退 3 格；找不到安全位置时提示失败并返回 false。
     *
     * @param player 释放技能的玩家
     * @param range  最远瞬移距离，单位为格
     * @return 找到安全落点并瞬移成功返回 true，否则返回 false
     */
    private static boolean endermanTeleport(ServerPlayer player, double range) {
        ServerLevel level = player.serverLevel();
        HitResult hit = player.pick(range, 0.0F, true);
        Vec3 target = hit.getLocation();
        Vec3 origin = player.position();
        Vec3 back = origin.subtract(target);
        double length = back.length();
        if (length > 1.0E-4D) {
            back = back.scale(1.0D / length);
        }
        Vec3 safe = null;
        for (double step = 0.0D; step <= 3.0D; step += 0.1D) {
            Vec3 candidate = target.add(back.scale(step));
            if (level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(candidate))) {
                safe = candidate;
                break;
            }
        }
        if (safe == null) {
            player.displayClientMessage(Component.translatable("transformation.ability.teleport_blocked")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
            return false;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.teleportTo(safe.x, safe.y, safe.z);
        level.playSound(null, safe.x, safe.y, safe.z,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /**
     * 末影螨技能，在周围随机瞬移一段距离。
     *
     * @param player 释放技能的玩家
     * @return 成功瞬移返回 true
     */
    private static boolean endermiteTeleport(ServerPlayer player) {
        return endermiteTeleport(player, 8.0D, 8.0D, 16);
    }

    /**
     * 末影螨技能，在周围随机瞬移一段距离。
     * <p>
     * 在水平与竖直范围内随机取落点并限制在世界高度内，
     * 若玩家正骑乘则先下马，再按给定次数尝试随机瞬移，全部失败时返回 false。
     *
     * @param player          释放技能的玩家
     * @param horizontalRange 水平方向最大偏移，单位为格
     * @param verticalRange   竖直方向最大偏移，单位为格
     * @param attempts        最多尝试的安全落点次数
     * @return 成功瞬移返回 true，否则返回 false
     */
    private static boolean endermiteTeleport(ServerPlayer player, double horizontalRange, double verticalRange, int attempts) {
        ServerLevel level = player.serverLevel();
        RandomSource random = player.getRandom();
        double baseX = player.getX();
        double baseY = player.getY();
        double baseZ = player.getZ();
        int tries = Math.max(1, attempts);
        int verticalSpan = Math.max(1, (int) Math.round(verticalRange * 2.0D));
        for (int i = 0; i < tries; i++) {
            double x = baseX + (random.nextDouble() - 0.5D) * horizontalRange * 2.0D;
            double y = Mth.clamp(baseY + (random.nextInt(verticalSpan) - verticalSpan / 2),
                    level.getMinBuildHeight(), level.getMaxBuildHeight() - 1);
            double z = baseZ + (random.nextDouble() - 0.5D) * horizontalRange * 2.0D;
            if (player.isPassenger()) {
                player.stopRiding();
            }
            if (player.randomTeleport(x, y, z, true)) {
                level.playSound(null, baseX, baseY, baseZ,
                        SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
                return true;
            }
        }
        return false;
    }

    /**
     * 烈焰人技能，按原版烈焰人节奏开始一轮逐颗连发：先蓄力，再每隔数刻发射一颗小火球，共随机 3~5 颗。
     * <p>
     * 已在连发中时直接返回 false，
     * 否则在 minCount 与 maxCount 之间随机火球数，登记下次发射刻与间隔刻后返回 true。
     *
     * @param player        释放技能的玩家
     * @param minCount      最少火球数
     * @param maxCount      最多火球数
     * @param chargeTicks   蓄力刻数
     * @param intervalTicks 每颗间隔刻数
     * @return 新一轮连发开始返回 true，已在连发中返回 false
     */
    private static boolean blazeShoot(ServerPlayer player, int minCount, int maxCount,
                                      int chargeTicks, int intervalTicks) {
        if (BLAZE_VOLLEYS.containsKey(player.getUUID())) {
            return false;
        }
        int low = Math.max(1, Math.min(minCount, maxCount));
        int high = Math.max(low, maxCount);
        int count = low + player.getRandom().nextInt(high - low + 1);
        long now = player.serverLevel().getGameTime();
        BLAZE_VOLLEYS.put(player.getUUID(), new BlazeVolley(
                now + Math.max(0L, chargeTicks), Math.max(1, intervalTicks), count));
        return true;
    }

    /**
     * 每 tick 推进烈焰人逐颗连发：蓄力结束后按间隔每次发射一颗，直到剩余耗尽。
     * <p>
     * 玩家死亡时直接清理状态，未到下次发射刻时跳过，
     * 否则发射一颗并按间隔排下一次，剩余为 0 时移除连发状态。
     *
     * @param player 服务端形变玩家
     */
    public static void tickBlazeVolley(ServerPlayer player) {
        BlazeVolley volley = BLAZE_VOLLEYS.get(player.getUUID());
        if (volley == null) {
            return;
        }
        if (!player.isAlive()) {
            BLAZE_VOLLEYS.remove(player.getUUID());
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (now < volley.nextShotTick()) {
            return;
        }
        shootBlazeFireball(player);
        int remaining = volley.remaining() - 1;
        if (remaining <= 0) {
            BLAZE_VOLLEYS.remove(player.getUUID());
        } else {
            BLAZE_VOLLEYS.put(player.getUUID(),
                    new BlazeVolley(now + volley.intervalTicks(), volley.intervalTicks(), remaining));
        }
    }

    /**
     * 按原版 BlazeAttackGoal 的三角分布散射发射一颗小火球，并播放原版发射音效。
     * <p>
     * 先沿视线做 32 格遮挡检测，将目标距离钳制在 4 至 32 格之间，
     * 再按原版散射幅度 sqrt(sqrt(目标距离平方)) * 0.5 * 2.297 做三角分布扰动后生成小火球。
     *
     * @param player 服务端形变玩家
     */
    private static void shootBlazeFireball(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        RandomSource random = player.getRandom();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(32.0D)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        double distance = hit.getType() == HitResult.Type.BLOCK
                ? Mth.clamp(eye.distanceTo(hit.getLocation()), 4.0D, 32.0D) : 16.0D;
        double spread = 2.297D * Math.sqrt(Math.sqrt(distance * distance)) * 0.5D;
        Vec3 target = eye.add(look.scale(distance));
        double centerY = player.getY(0.5);
        Vec3 dir = new Vec3(
                random.triangle(target.x - player.getX(), spread),
                target.y - centerY,
                random.triangle(target.z - player.getZ(), spread)
        ).normalize();
        SmallFireball fireball = new SmallFireball(level, player, dir);
        fireball.setPos(player.getX(), centerY + 0.5D, player.getZ());
        level.addFreshEntity(fireball);
        level.levelEvent(null, 1018, player.blockPosition(), 0);
    }

    /**
     * 骷髅、沼骸、流浪者技能，朝视线方向射出一支箭矢。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean shootArrow(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Arrow arrow = new Arrow(EntityType.ARROW, level);
        arrow.setOwner(player);
        arrow.setBaseDamage(2.0D);
        arrow.shoot(look.x, look.y, look.z, 1.6F, 0.0F);
        arrow.setPos(player.getX() + look.x * 0.6D, player.getEyeY() - 0.1D + look.y * 0.6D,
                player.getZ() + look.z * 0.6D);
        level.addFreshEntity(arrow);
        playAt(level, player, SoundEvents.ARROW_SHOOT, 1.0F, 1.0F);
        return true;
    }

    /**
     * 旋风人技能，朝视线方向召唤一颗风弹。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean shootWindCharge(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        WindCharge charge = new WindCharge(player, level, player.getX(), player.getEyeY() - 0.1D, player.getZ());
        charge.shoot(look.x, look.y, look.z, 0.7F, 0.0F);
        level.addFreshEntity(charge);
        playAt(level, player, SoundEvents.BREEZE_SHOOT, 1.5F, 1.0F);
        return true;
    }

    /**
     * 远古守卫者技能，锁定视线目标后从眼睛射出原版激光，持续期间每秒伤害递增。
     * <p>
     * 先做 16 格的实体射线查找，再检查视线是否被方块挡住，任一不满足时提示失败；
     * 启动时向附近所有玩家广播激光包（第一人称自己也不渲染假实体，不能只发给释放者）。
     *
     * @param player       释放技能的玩家
     * @param durationTicks 激光持续刻数
     * @param damageStep   每秒递增的伤害量
     * @return 找到目标并成功启动返回 true，否则返回 false
     */
    private static boolean elderGuardianBeam(ServerPlayer player, int durationTicks, float damageStep) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(16.0D));
        AABB search = player.getBoundingBox().expandTowards(look.scale(16.0D)).inflate(1.0D);
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                level, player, eye, end, search,
                entity -> entity instanceof LivingEntity && !entity.isSpectator() && entity != player);
        if (!(hit != null && hit.getEntity() instanceof LivingEntity target)) {
            player.displayClientMessage(Component.translatable("transformation.ability.beam_no_target"), true);
            return false;
        }
        var blockHit = level.clip(new ClipContext(eye, eye.add(look.scale(target.distanceTo(player))),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("transformation.ability.beam_no_target"), true);
            return false;
        }
        long now = level.getGameTime();
        int duration = Math.max(20, durationTicks);
        ELDER_BEAMS.put(player.getUUID(), new ElderBeam(target.getId(), now, now + duration, now, damageStep, 0));
        PacketDistributor.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(),
                64.0D, new S2CBeamPayload(player.getId(), target.getId(), duration));
        playAt(level, player, SoundEvents.GUARDIAN_ATTACK, 1.0F, 1.0F);
        return true;
    }

    /**
     * 每 tick 推进远古守卫者激光：每秒结算一次递增伤害，目标失效或时间到则停止。
     * <p>
     * 末跳在 endTick 当刻结算、下一刻才停，避免少一跳，hitCount 决定当跳倍率以避免首跳翻倍；
     * 玩家死亡、超时、目标失效或距离超过 24 格时清理状态并广播停止包。
     *
     * @param player 服务端形变玩家
     */
    public static void tickElderBeam(ServerPlayer player) {
        ElderBeam beam = ELDER_BEAMS.get(player.getUUID());
        if (beam == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        Entity target = level.getEntity(beam.targetId());
        if (!player.isAlive() || now > beam.endTick() || !(target instanceof LivingEntity living)
                || !living.isAlive() || living.distanceTo(player) > 24.0D) {
            ELDER_BEAMS.remove(player.getUUID());
            PacketDistributor.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(),
                    64.0D, new S2CBeamPayload(player.getId(), beam.targetId(), 0));
            return;
        }
        if (now - beam.lastHitTick() >= 20L) {
            float damage = beam.damageStep() * (beam.hitCount() + 1);
            living.hurt(player.damageSources().indirectMagic(player, player), damage);
            ELDER_BEAMS.put(player.getUUID(),
                    new ElderBeam(beam.targetId(), beam.startTick(), beam.endTick(), now,
                            beam.damageStep(), beam.hitCount() + 1));
        }
    }

    /**
     * 幻术师技能，在玩家周围生成 4 个纯视觉分身并让自己隐身 10 秒。
     * <p>
     * 分身由各客户端渲染假实体实现，不生成带 AI 的真实生物，避免额外索敌与碰撞；
     * 持续刻数至少 20 刻，分身数量钳制在 1 至 8 之间。
     *
     * @param player        释放技能的玩家
     * @param count         分身数量
     * @param durationTicks 隐身与分身持续刻数
     * @return 始终成功
     */
    private static boolean illusionerClones(ServerPlayer player, int count, int durationTicks) {
        ServerLevel level = player.serverLevel();
        int duration = Math.max(20, durationTicks);
        int clones = Mth.clamp(count, 1, 8);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, duration, 0, false, false));
        PacketDistributor.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(),
                64.0D, new S2CIllusionPayload(player.getId(), clones, duration));
        playAt(level, player, SoundEvents.ILLUSIONER_CAST_SPELL, 1.0F, 1.0F);
        return true;
    }

    /**
     * 潜影贝技能，朝准星目标发射一颗会自动追踪的潜影贝漂浮子弹。
     * <p>
     * 先做 24 格的实体射线查找与视线遮挡检查，任一不满足时提示失败并返回 false，
     * 通过检查后按玩家朝向轴生成追踪子弹。
     *
     * @param player 释放技能的玩家
     * @return 找到目标并成功发射返回 true，否则返回 false
     */
    private static boolean shulkerBullet(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(24.0D));
        AABB search = player.getBoundingBox().expandTowards(look.scale(24.0D)).inflate(1.0D);
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                level, player, eye, end, search,
                entity -> entity instanceof LivingEntity && !entity.isSpectator() && entity != player);
        if (!(hit != null && hit.getEntity() instanceof LivingEntity target)) {
            player.displayClientMessage(Component.translatable("transformation.ability.beam_no_target"), true);
            return false;
        }
        var blockHit = level.clip(new ClipContext(eye, eye.add(look.scale(target.distanceTo(player))),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("transformation.ability.beam_no_target"), true);
            return false;
        }
        ShulkerBullet bullet = new ShulkerBullet(level, player, target, player.getDirection().getAxis());
        level.addFreshEntity(bullet);
        playAt(level, player, SoundEvents.SHULKER_SHOOT, 1.0F, 1.0F);
        return true;
    }

    /**
     * 凋灵技能，沿视线方向发射一颗原版凋零头，命中后爆炸并施加凋零。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean witherSkull(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 origin = player.getEyePosition().add(0.0D, 0.25D, 0.0D);
        Vec3 look = player.getLookAngle();
        WitherSkull skull = new WitherSkull(level, player, look.normalize());
        skull.setOwner(player);
        skull.setPosRaw(origin.x, origin.y, origin.z);
        level.addFreshEntity(skull);
        playAt(level, player, SoundEvents.WITHER_SHOOT, 1.0F, 1.0F);
        return true;
    }

    /**
     * 末影龙技能，从龙首位置吐出一颗原版龙息弹，命中后生成龙息区域效果云。
     * <p>
     * 先按朝向算出龙首前端位置，再沿视线做遮挡检测把发射点前推至墙面之前，
     * 避免贴墙发射时龙息弹立即卡在身体内。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean dragonFireball(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle().normalize();
        float yawRad = player.getYRot() * (float) (Math.PI / 180.0D);
        Vec3 horizontal = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
        Vec3 muzzle = player.position().add(0.0D, 0.5D, 0.0D).add(horizontal.scale(2.0D));
        double maxDistance = MorphTraits.ENDER_DRAGON_FIREBALL_DISTANCE;
        BlockHitResult hit = level.clip(new ClipContext(muzzle, muzzle.add(look.scale(maxDistance)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double distance = hit.getType() == HitResult.Type.BLOCK
                ? Mth.clamp(muzzle.distanceTo(hit.getLocation()) - 0.3D, 0.5D, maxDistance)
                : maxDistance;
        Vec3 origin = muzzle.add(look.scale(distance));
        DragonFireball fireball = new DragonFireball(level, player, look);
        fireball.setOwner(player);
        fireball.setPosRaw(origin.x, origin.y, origin.z);
        level.addFreshEntity(fireball);
        playAt(level, player, SoundEvents.ENDER_DRAGON_SHOOT, 1.5F, 1.0F);
        return true;
    }

    /**
     * 恶魂技能，朝视线方向发射一颗大火球。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean ghastShoot(ServerPlayer player) {
        return ghastShoot(player, 1);
    }

    /**
     * 恶魂技能，朝视线方向发射一颗大火球。
     *
     * @param player         释放技能的玩家
     * @param explosionPower 火球爆炸威力
     * @return 始终成功
     */
    private static boolean ghastShoot(ServerPlayer player, int explosionPower) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        LargeFireball fireball = new LargeFireball(level, player, look, Math.max(0, explosionPower));
        fireball.setPos(player.getX() + look.x * 1.5D, player.getEyeY() + 0.5D, player.getZ() + look.z * 1.5D);
        level.addFreshEntity(fireball);
        playAt(level, player, SoundEvents.GHAST_SHOOT, 1.0F, 1.0F);
        return true;
    }

    /**
     * 唤魔者技能，沿视线方向依次生成一排尖牙。
     *
     * @param player 释放技能的玩家
     * @return 至少生成一枚尖牙返回 true
     */
    private static boolean evokerFangs(ServerPlayer player) {
        return evokerFangs(player, 8);
    }

    /**
     * 唤魔者技能，沿视线方向依次生成一排尖牙。
     * <p>
     * 沿水平朝向逐格推进，遇到地面不坚固或上方非空气时提前停止；
     * 视觉上始终播放施法音效，是否生成尖牙由返回值体现。
     *
     * @param player 释放技能的玩家
     * @param count  最多生成的尖牙数量
     * @return 至少生成一枚尖牙返回 true，否则返回 false
     */
    private static boolean evokerFangs(ServerPlayer player, int count) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Vec3 facing = new Vec3(look.x, 0.0D, look.z);
        if (facing.lengthSqr() < 1.0E-4D) {
            return false;
        }
        facing = facing.normalize();
        Vec3 origin = player.position();
        boolean spawned = false;
        for (int i = 0; i < Math.max(0, count); i++) {
            origin = origin.add(facing);
            BlockPos groundPos = BlockPos.containing(origin).below();
            BlockState ground = level.getBlockState(groundPos);
            BlockPos spawnPos = groundPos.above();
            if (!ground.isFaceSturdy(level, groundPos, Direction.UP) || !level.isEmptyBlock(spawnPos)) {
                break;
            }
            EvokerFangs fangs = new EvokerFangs(level, origin.x, groundPos.getY() + 1.0D, origin.z,
                    player.getYRot(), i * 2, player);
            level.addFreshEntity(fangs);
            spawned = true;
        }
        playAt(level, player, SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.0F);
        return spawned;
    }

    /** 女巫技能可投掷的药水类型。 */
    private static final List<Holder<Potion>> WITCH_POTIONS = List.of(
            Potions.HARMING, Potions.POISON, Potions.SLOWNESS, Potions.WEAKNESS);

    /**
     * 女巫技能，朝视线方向投掷一瓶随机减益喷溅药水。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean witchPotion(ServerPlayer player) {
        return witchPotion(player, 0.75F);
    }

    /**
     * 女巫技能，朝视线方向投掷一瓶随机减益喷溅药水。
     * <p>
     * 从减益药水列表中按世界随机数选一种，装填为喷溅药水后按玩家朝向与给定速度投出。
     *
     * @param player 释放技能的玩家
     * @param speed  投掷速度
     * @return 始终成功
     */
    private static boolean witchPotion(ServerPlayer player, float speed) {
        ServerLevel level = player.serverLevel();
        ThrownPotion potion = new ThrownPotion(level, player);
        Holder<Potion> chosen = WITCH_POTIONS.get(level.getRandom().nextInt(WITCH_POTIONS.size()));
        potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, chosen));
        potion.shootFromRotation(player, player.getXRot(), player.getYRot(), -20.0F, speed, 8.0F);
        level.addFreshEntity(potion);
        playAt(level, player, SoundEvents.WITCH_THROW, 1.0F, 1.0F);
        return true;
    }

    /**
     * 雪傀儡技能，朝视线方向扇形抛射雪球。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean snowGolemVolley(ServerPlayer player) {
        return snowGolemVolley(player, 10, 10.0F, 1.5F);
    }

    /**
     * 雪傀儡技能，朝视线方向扇形抛射雪球。
     * <p>
     * 在俯仰与转向两个方向上各按 scatter 范围随机偏移，逐颗生成雪球后播放一次投掷音效。
     *
     * @param player 释放技能的玩家
     * @param count  雪球数量
     * @param spread 散射角度范围，单位为度
     * @param speed  抛射速度
     * @return 始终成功
     */
    private static boolean snowGolemVolley(ServerPlayer player, int count, float spread, float speed) {
        ServerLevel level = player.serverLevel();
        RandomSource random = level.getRandom();
        for (int i = 0; i < Math.max(0, count); i++) {
            Snowball snowball = new Snowball(level, player);
            snowball.setItem(new ItemStack(Items.SNOWBALL));
            snowball.shootFromRotation(player,
                    player.getXRot() + (random.nextFloat() * spread - spread / 2.0F),
                    player.getYRot() + (random.nextFloat() * spread - spread / 2.0F),
                    0.0F, speed, 1.0F);
            level.addFreshEntity(snowball);
        }
        playAt(level, player, SoundEvents.SNOWBALL_THROW, 0.5F, 1.0F);
        return true;
    }

    /**
     * 羊驼技能，朝视线方向喷出一口口水。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean llamaSpit(ServerPlayer player) {
        return llamaSpit(player, 1.5F);
    }

    /**
     * 羊驼技能，朝视线方向喷出一口口水。
     *
     * @param player 释放技能的玩家
     * @param speed  抛射速度
     * @return 始终成功
     */
    private static boolean llamaSpit(ServerPlayer player, float speed) {
        ServerLevel level = player.serverLevel();
        LlamaSpit spit = new LlamaSpit(EntityType.LLAMA_SPIT, level);
        spit.setOwner(player);
        spit.setPos(player.getX(), player.getEyeY() - 0.1D, player.getZ());
        spit.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, speed, 10.0F);
        level.addFreshEntity(spit);
        playAt(level, player, SoundEvents.LLAMA_SPIT, 1.0F, 1.0F);
        return true;
    }

    /**
     * 监守者技能，向视线方向释放音爆并击退命中的生物。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean wardenSonicBoom(ServerPlayer player) {
        return wardenSonicBoom(player, 15.0D, 10.0F, 2.0D);
    }

    /**
     * 监守者技能，向视线方向释放音爆并击退命中的生物。
     * <p>
     * 沿视线射线遍历范围内的生物，只结算离眼睛最近的那次碰撞点上的伤害与击退，
     * 最后在最近命中处播放音爆粒子与音效。
     *
     * @param player    释放技能的玩家
     * @param range     射线最远距离，单位为格
     * @param damage    命中伤害
     * @param knockback 命中击退强度
     * @return 始终成功
     */
    private static boolean wardenSonicBoom(ServerPlayer player, double range, float damage, double knockback) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        AABB search = new AABB(eye, end).inflate(1.5D);
        Vec3 hitPos = end;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, search,
                entity -> entity != player && entity.isAlive() && !entity.isSpectator())) {
            var clip = target.getBoundingBox().inflate(0.5D).clip(eye, end);
            if (clip.isPresent() && eye.distanceTo(clip.get()) <= eye.distanceTo(hitPos)) {
                hitPos = clip.get();
                target.hurt(player.damageSources().sonicBoom(player), damage);
                target.push(look.x * knockback, 0.15D, look.z * knockback);
            }
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, hitPos.x, hitPos.y, hitPos.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        playAt(level, player, SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 1.0F);
        return true;
    }

    /**
     * 牛技能，手持空铁桶时产出一桶奶并获得短暂饥饿。
     *
     * @param player 释放技能的玩家
     * @return 成功产奶返回 true，没有空铁桶返回 false
     */
    private static boolean cowMilk(ServerPlayer player) {
        return cowMilk(player, 200);
    }

    /**
     * 牛技能，手持空铁桶时产出一桶奶并获得短暂饥饿。
     * <p>
     * 先检查双手是否持有空桶，持有时替换或塞入背包并施加饥饿效果，
     * 没有空桶时提示失败并返回 false。
     *
     * @param player      释放技能的玩家
     * @param hungerTicks 饥饿状态持续刻数
     * @return 成功产奶返回 true，没有空铁桶返回 false
     */
    private static boolean cowMilk(ServerPlayer player, int hungerTicks) {
        ServerLevel level = player.serverLevel();
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.is(Items.BUCKET)) {
                continue;
            }
            ItemStack milk = new ItemStack(Items.MILK_BUCKET);
            if (stack.getCount() == 1) {
                player.setItemInHand(hand, milk);
            } else {
                stack.shrink(1);
                if (!player.addItem(milk)) {
                    player.drop(milk, false);
                }
            }
            if (hungerTicks > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, hungerTicks, 0));
            }
            playAt(level, player, SoundEvents.COW_MILK, 1.0F, 1.0F);
            return true;
        }
        player.displayClientMessage(Component.translatable("transformation.ability.cow_need_bucket"), true);
        playAt(level, player, SoundEvents.COW_AMBIENT, 1.0F, 1.0F);
        return false;
    }

    /**
     * 哞菇技能：直接得到一碗蘑菇煲（进背包，满了掉脚边），并让自身获得短暂饥饿。
     * <p>
     * 不再需要手持空桶或碗，按 V 键即可产出；饥饿刻数为 0 时不施加效果。
     *
     * @param player      释放技能的玩家
     * @param hungerTicks 饥饿状态持续刻数
     * @return 始终返回 true（蘑菇煲已入包或落地）
     */
    private static boolean mooshroomStew(ServerPlayer player, int hungerTicks) {
        ItemStack stew = new ItemStack(Items.MUSHROOM_STEW);
        if (!player.getInventory().add(stew)) {
            player.spawnAtLocation(stew);
        }
        if (hungerTicks > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, hungerTicks, 0));
        }
        playAt(player.serverLevel(), player, SoundEvents.MOOSHROOM_MILK, 1.0F, 1.0F);
        return true;
    }

    /**
     * 羊技能：手持剪刀时剪下羊毛掉在脚边，未持剪刀则提示并失败。
     *
     * @param player 释放技能的玩家
     * @param count  剪下的羊毛数量
     * @return 成功剪毛返回 true，否则返回 false
     */
    private static boolean shearWool(ServerPlayer player, int count) {
        boolean hasShears = false;
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).is(Items.SHEARS)) {
                hasShears = true;
                break;
            }
        }
        if (!hasShears) {
            player.displayClientMessage(Component.translatable("transformation.ability.sheep_need_shears"), true);
            return false;
        }
        ItemStack wool = new ItemStack(Items.WHITE_WOOL, Math.clamp(count, 1, 64));
        player.spawnAtLocation(wool);
        playAt(player.serverLevel(), player, SoundEvents.SHEEP_SHEAR, 1.0F, 1.0F);
        return true;
    }

    /**
     * 嗅探兽技能：站在可嗅探方块上时开始嗅探，动画结束后掉出随机嗅探战利品。
     * <p>
     * 只校验站立方块是否命中 sniff_dig_blocks 标签；实际掉落延迟到 tickSniffDig。
     *
     * @param player 释放技能的玩家
     * @return 开始嗅探返回 true，否则返回 false
     */
    private static boolean sniffDig(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos below = player.getOnPos();
        if (!level.getBlockState(below).is(MODBlockTags.SNIFF_DIG_BLOCKS)) {
            player.displayClientMessage(Component.translatable("transformation.ability.sniff_wrong_block"), true);
            return false;
        }
        long now = level.getGameTime();
        SNIFF_DIGS.put(player.getUUID(), now + MorphTraits.SNIFF_DIG_TICKS);
        SNIFFING_PLAYERS.put(player.getId(), now);
        PacketDistributor.sendToPlayer(player, new S2CSniffPayload(player.getId()));
        playAt(level, player, SoundEvents.SNIFFER_SNIFFING, 1.0F, 1.0F);
        return true;
    }

    /**
     * 每 tick 推进嗅探挖掘，到时掉出随机嗅探战利品。
     * <p>
     * 玩家死亡或未到完成刻时直接返回，到时则清理嗅探与激光状态并随机掉出一种战利品。
     *
     * @param player 正在嗅探的服务端玩家
     */
    public static void tickSniffDig(ServerPlayer player) {
        Long readyAt = SNIFF_DIGS.get(player.getUUID());
        if (readyAt == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!player.isAlive() || level.getGameTime() < readyAt) {
            return;
        }
        SNIFF_DIGS.remove(player.getUUID());
        SNIFFING_PLAYERS.remove(player.getId());
        ELDER_BEAMS.remove(player.getUUID());
        Item[] loot = {Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD, Items.WHEAT_SEEDS,
                Items.BEETROOT_SEEDS, Items.CARROT, Items.POTATO};
        ItemStack drop = new ItemStack(loot[player.getRandom().nextInt(loot.length)]);
        player.spawnAtLocation(drop);
        playAt(level, player, SoundEvents.SNIFFER_DIGGING, 1.0F, 1.0F);
    }

    /** 判断玩家当前是否处于嗅探动画中，供客户端动画同步读取。 */
    public static boolean isSniffDigging(ServerPlayer player) {
        return SNIFF_DIGS.containsKey(player.getUUID());
    }

    /**
     * 雪傀儡形变行走时在脚下留下雪层，逻辑与原版 SnowGolem.aiStep 一致：
     * 在脚边四个偏移格上，若该格是空气且雪可以存活，就放置一层雪并发出方块放置事件。
     * <p>
     * 只处理服务端玩家，且遵循 canEntityGrief（如禁止破坏的规则下不留雪）。
     *
     * @param player 服务端形变玩家
     */
    public static void leaveSnowTrail(ServerPlayer player) {
        if (!MorphTraits.hasSnowTrails(MorphTraits.currentType(player))) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!EventHooks.canEntityGrief(level, player)) {
            return;
        }
        BlockState snow = Blocks.SNOW.defaultBlockState();
        for (int i = 0; i < 4; i++) {
            int x = Mth.floor(player.getX() + (i % 2 * 2 - 1) * 0.25F);
            int y = Mth.floor(player.getY());
            int z = Mth.floor(player.getZ() + (i / 2 * 2 - 1) * 0.25F);
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).isAir() && snow.canSurvive(level, pos)) {
                level.setBlockAndUpdate(pos, snow);
                level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, snow));
            }
        }
    }

    /**
     * 末影龙形变飞行时撞破前方低硬度方块。
     * <p>
     * 仅当玩家处于创造飞行且非旁观、形态命中 ender_dragon_break 标签时生效；
     * 按原版 EnderDragon.checkWalls 的口径，在玩家碰撞箱扫过的前方通道内清除硬度低于黑曜石（50）
     * 且非 DRAGON_IMMUNE / DRAGON_TRANSPARENT 的方块，遇到硬方块即停止不穿透，不掉落物品。
     * 通道宽度与高度直接取自玩家实际碰撞箱，确保飞行路径与碰撞箱一致，不会被未破方块卡住。
     *
     * @param player 服务端形变玩家
     */
    public static void tickEnderDragonBreak(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !player.getAbilities().flying
                || !MorphTraits.hasEnderDragonBreak(MorphTraits.currentType(player))) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (player.tickCount % MorphTraits.ENDER_DRAGON_BREAK_INTERVAL_TICKS != 0
                || !EventHooks.canEntityGrief(level, player)) {
            return;
        }
        float yawRad = player.getYRot() * (float) (Math.PI / 180.0D);
        Vec3 forward = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
        float width = player.getBbWidth();
        float height = player.getBbHeight();
        Vec3 center = player.position().add(0.0D, height * 0.5D, 0.0D);
        double minDistance = Math.max(width * 0.5D, MorphTraits.ENDER_DRAGON_BREAK_MIN_DISTANCE);
        double maxDistance = MorphTraits.ENDER_DRAGON_BREAK_DISTANCE + 1.0D;
        double halfWidth = width * 0.5D + 0.5D;
        Vec3 near = center.add(forward.scale(minDistance));
        Vec3 far = center.add(forward.scale(maxDistance));
        AABB area = new AABB(
                Math.min(near.x, far.x) - halfWidth, player.getY() - 0.5D, Math.min(near.z, far.z) - halfWidth,
                Math.max(near.x, far.x) + halfWidth, player.getY() + height + 0.5D,
                Math.max(near.z, far.z) + halfWidth);
        if (destroyDragonBlocks(level, player, area, center, forward, minDistance, maxDistance)) {
            level.levelEvent(2008, player.blockPosition(), 0);
        }
    }

    /**
     * 判断末影龙能否破坏指定方块，沿用原版 DRAGON_IMMUNE 与硬度上限规则。
     *
     * @param level  服务端世界
     * @param pos    方块位置
     * @param state  方块状态
     * @param player 形变玩家
     * @return 可破坏返回 true，否则返回 false
     */
    private static boolean canDragonBreak(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0.0F && hardness < MorphTraits.ENDER_DRAGON_MAX_BLOCK_HARDNESS
                && !state.is(BlockTags.DRAGON_IMMUNE)
                && CommonHooks.canEntityDestroy(level, pos, player);
    }

    /**
     * 清除碰撞盒内可被末影龙破坏的方块，播放破坏粒子与音效但不掉落物品。
     * <p>
     * 逐个候选方块做从玩家中心到该方块的遮挡检查，任何硬方块或龙免疫方块都会挡住其后的方块，
     * 避免单条中心射线漏判侧方硬墙导致穿透，也不会破坏玩家脚下或身后的方块。
     *
     * @param level       服务端世界
     * @param player      形变玩家
     * @param area        龙首与龙颈扫过的碰撞盒
     * @param center      玩家身体中心
     * @param forward     水平朝向单位向量
     * @param minDistance 允许破坏的最近距离，避免拆掉飞行路径下的地面
     * @param maxDistance 允许破坏的最远距离
     * @return 至少破坏了一个方块返回 true，否则返回 false
     */
    private static boolean destroyDragonBlocks(ServerLevel level, ServerPlayer player, AABB area,
                                               Vec3 center, Vec3 forward, double minDistance, double maxDistance) {
        boolean broke = false;
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(area.minX), Mth.floor(area.minY), Mth.floor(area.minZ),
                Mth.floor(area.maxX), Mth.floor(area.maxY), Mth.floor(area.maxZ))) {
            Vec3 target = Vec3.atCenterOf(pos);
            double along = target.subtract(center).dot(forward);
            if (along < minDistance - 0.5D || along > maxDistance + 0.5D) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(BlockTags.DRAGON_TRANSPARENT)
                    || !canDragonBreak(level, pos, state, player)) {
                continue;
            }
            if (isDragonBlocked(level, player, center, target)) {
                continue;
            }
            if (level.removeBlock(pos, false)) {
                level.levelEvent(null, 2001, pos, net.minecraft.world.level.block.Block.getId(state));
                broke = true;
            }
        }
        return broke;
    }

    /**
     * 检查玩家中心到目标方块的连线上是否有不可破坏的方块遮挡。
     * <p>
     * 按 0.3 格步长采样连线上的方块，遇到非空气、非龙透明且不可破坏的方块时返回 true，
     * 到达目标方块前停止。
     *
     * @param level  服务端世界
     * @param player 形变玩家
     * @param from   起点（玩家身体中心）
     * @param to     目标方块中心
     * @return 遇到硬方块或龙免疫方块返回 true，否则返回 false
     */
    private static boolean isDragonBlocked(ServerLevel level, ServerPlayer player, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length <= 0.5D) {
            return false;
        }
        Vec3 step = delta.scale(0.3D / length);
        for (double d = 0.5D; d < length - 0.3D; d += 0.3D) {
            BlockPos probe = BlockPos.containing(from.add(step.scale(d / 0.3D)));
            if (probe.equals(BlockPos.containing(to))) {
                break;
            }
            BlockState state = level.getBlockState(probe);
            if (!state.isAir() && !state.is(BlockTags.DRAGON_TRANSPARENT)
                    && !canDragonBreak(level, probe, state, player)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 通用伤害射线技能，沿视线方向对命中的生物造成可配置伤害与击退。
     * <p>
     * 伤害、距离、击退与是否无视护甲都由 JSON 参数决定，可同时命中射线上多个目标；
     * 命中与否都视为释放成功并进入冷却。
     *
     * @param player      释放技能的玩家
     * @param range       射线最远距离，单位为格
     * @param damage      命中伤害
     * @param knockback   命中击退强度
     * @param bypassArmor 是否无视护甲，为真时改用魔法伤害
     * @return 始终成功
     */
    private static boolean damageRay(ServerPlayer player, double range, float damage, double knockback, boolean bypassArmor) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(Math.max(0.0D, range)));
        AABB search = new AABB(eye, end).inflate(1.5D);
        DamageSource source = damageSource(player, bypassArmor);
        Vec3 hitPos = end;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, search,
                entity -> entity != player && entity.isAlive() && !entity.isSpectator())) {
            var clip = target.getBoundingBox().inflate(0.3D).clip(eye, end);
            if (clip.isPresent()) {
                Vec3 point = clip.get();
                if (eye.distanceTo(point) <= eye.distanceTo(hitPos)) {
                    hitPos = point;
                }
                target.hurt(source, damage);
                target.push(look.x * knockback, 0.1D, look.z * knockback);
            }
        }
        level.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 6, 0.2D, 0.2D, 0.2D, 0.05D);
        playAt(level, player, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
        return true;
    }

    /**
     * 通用范围伤害技能，对自身周围一定半径内的生物造成可配置伤害与击退。
     * <p>
     * 范围按球面距离判定，不含释放者自己；伤害、半径、击退与是否无视护甲由 JSON 参数决定。
     *
     * @param player      释放技能的玩家
     * @param radius      作用半径，单位为格
     * @param damage      命中伤害
     * @param knockback   命中击退强度
     * @param bypassArmor 是否无视护甲，为真时改用魔法伤害
     * @return 始终成功
     */
    private static boolean damageArea(ServerPlayer player, double radius, float damage, double knockback, boolean bypassArmor) {
        ServerLevel level = player.serverLevel();
        double r = Math.max(0.0D, radius);
        double radiusSqr = r * r;
        AABB area = player.getBoundingBox().inflate(r);
        DamageSource source = damageSource(player, bypassArmor);
        Vec3 center = player.position();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity != player && entity.isAlive() && !entity.isSpectator())) {
            if (target.distanceToSqr(player) > radiusSqr) {
                continue;
            }
            target.hurt(source, damage);
            Vec3 direction = target.position().subtract(center);
            Vec3 flat = new Vec3(direction.x, 0.0D, direction.z);
            if (flat.lengthSqr() > 1.0E-4D) {
                flat = flat.normalize();
            }
            target.push(flat.x * knockback, 0.15D, flat.z * knockback);
        }
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX(), player.getY(0.6D), player.getZ(),
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        playAt(level, player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
        return true;
    }

    /**
     * 状态效果技能，把 JSON effects 列表里的状态效果加给自己或周围生物。
     * <p>
     * target 参数为 self 时效果加给释放者，为 nearby 时加给半径内的其他生物
     * （radius 默认 5 格，include_self 默认 false）；未知效果 id 记一次警告后跳过，
     * 没有任何有效效果时不进入冷却。
     *
     * @param player 释放技能的玩家
     * @param params 技能参数与效果列表
     * @return 至少施加成功一个效果返回 true，否则返回 false
     */
    private static boolean applyEffects(ServerPlayer player, AbilityParams params) {
        if (params.effects().isEmpty()) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        String target = params.getString("target", "self");
        if ("nearby".equalsIgnoreCase(target)) {
            double radius = Math.max(0.0D, params.getDouble("radius", 5.0D));
            double radiusSqr = radius * radius;
            boolean includeSelf = params.getBoolean("include_self", false);
            boolean applied = false;
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                    entity -> entity.isAlive() && !entity.isSpectator() && (includeSelf || entity != player))) {
                if (entity.distanceToSqr(player) <= radiusSqr) {
                    applied |= applyEffectsTo(entity, params.effects());
                }
            }
            playAt(level, player, SoundEvents.SPLASH_POTION_BREAK, 1.0F, 1.0F);
            return applied;
        }
        boolean applied = applyEffectsTo(player, params.effects());
        playAt(level, player, SoundEvents.WITCH_DRINK, 1.0F, 1.0F);
        return applied;
    }

    /**
     * 把一组状态效果施加到目标生物身上。
     * <p>
     * 逐个从注册表查找效果 id，未找到时记一次警告后跳过，
     * 找到则按配置的时长与等级施加。
     *
     * @param target  目标生物
     * @param effects 效果列表
     * @return 至少施加成功一个效果返回 true，否则返回 false
     */
    private static boolean applyEffectsTo(LivingEntity target, List<EffectSpec> effects) {
        boolean applied = false;
        for (EffectSpec spec : effects) {
            Holder<MobEffect> effect = BuiltInRegistries.MOB_EFFECT.getHolder(spec.effect()).orElse(null);
            if (effect == null) {
                if (WARNED_UNKNOWN_IDS.add("effect:" + spec.effect())) {
                    Transformation.LOGGER.warn("Unknown mob effect '{}' in ability effects, ignored", spec.effect());
                }
                continue;
            }
            target.addEffect(new MobEffectInstance(effect, spec.duration(), spec.amplifier()));
            applied = true;
        }
        return applied;
    }

    /**
     * 按是否无视护甲选择技能伤害来源。
     * <p>
     * 默认用生物攻击伤害（受护甲减免且归属释放者），开启无视护甲时改用间接魔法伤害，
     * 两种来源都会把伤害记在释放者名下，击杀与敌意判定能正常归属。
     *
     * @param player      释放技能的玩家
     * @param bypassArmor 是否无视护甲
     * @return 对应的伤害来源
     */
    private static DamageSource damageSource(ServerPlayer player, boolean bypassArmor) {
        return bypassArmor
                ? player.damageSources().indirectMagic(player, player)
                : player.damageSources().mobAttack(player);
    }

    /**
     * 给予物品技能，把 JSON 里 params.item 指定的物品放进玩家背包。
     * <p>
     * item 填物品资源 id（如 minecraft:armadillo_scute），count 默认 1；
     * 物品 id 不存在时记一次警告并返回 false（不进入冷却），背包满时掉落在玩家脚下。
     *
     * @param player 释放技能的玩家
     * @param params 技能参数
     * @return 成功给予物品返回 true，否则返回 false
     */
    private static boolean giveItem(ServerPlayer player, AbilityParams params) {
        ItemStack stack = resolveItemStack(params, "give_item");
        if (stack == null) {
            return false;
        }
        if (!player.getInventory().add(stack)) {
            player.spawnAtLocation(stack);
        }
        playAt(player.serverLevel(), player, SoundEvents.ITEM_PICKUP, 1.0F, 1.0F);
        return true;
    }

    /**
     * 掉落物品技能，把 JSON 里 params.item 指定的物品直接掉在玩家脚下。
     * <p>
     * 与 give_item 共用 item/count 参数解析，但不进背包；技能 id 为 drop_item，
     * 需要「产出在地上」而不是「塞进背包」的形态改用它。
     *
     * @param player 释放技能的玩家
     * @param params 技能参数
     * @return 成功掉落返回 true，否则返回 false
     */
    private static boolean dropItem(ServerPlayer player, AbilityParams params) {
        ItemStack stack = resolveItemStack(params, "drop_item");
        if (stack == null) {
            return false;
        }
        player.spawnAtLocation(stack);
        playAt(player.serverLevel(), player, SoundEvents.ITEM_PICKUP, 1.0F, 1.0F);
        return true;
    }

    /**
     * 解析技能参数里的 item 与 count，生成待给予或待掉落的物品堆。
     * <p>
     * 先读取 item 资源 id 并在注册表查找，缺失或无效时记一次警告并返回 null；
     * 找到时按 count 生成物品堆，数量钳制在 1 至 6400 之间。
     *
     * @param params    技能参数
     * @param abilityId 技能 id，仅用于未知物品时去重日志
     * @return 物品堆，物品 id 缺失或无效时返回 null
     */
    @Nullable
    private static ItemStack resolveItemStack(AbilityParams params, String abilityId) {
        String itemId = params.getString("item", "");
        if (itemId == null || itemId.isBlank()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null) {
            if (WARNED_UNKNOWN_IDS.add(abilityId + ":" + itemId)) {
                Transformation.LOGGER.warn("Unknown item '{}' in {} ability, ignored", itemId, abilityId);
            }
            return null;
        }
        int count = Math.clamp(params.getInt("count", 1), 1, 6400);
        return new ItemStack(item, count);
    }

    /**
     * 在玩家位置播放一个音效。
     *
     * @param level   服务端世界
     * @param player  玩家
     * @param sound   音效事件
     * @param volume  音量
     * @param pitch   音高
     */
    private static void playAt(ServerLevel level, ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /**
     * 由冷却与释放逻辑组成的简单技能。
     *
     * @param cooldownTicks 冷却时长，单位为游戏刻
     * @param action        技能释放逻辑，返回是否成功释放
     */
    private record SimpleAbility(int cooldownTicks, Predicate<ServerPlayer> action) implements MorphAbility {

        /**
         * 释放技能。
         *
         * @param player 释放技能的玩家
         * @return 技能内部判定释放成功返回 true，否则返回 false
         */
        @Override
        public boolean use(ServerPlayer player) {
            return this.action.test(player);
        }
    }

    /**
     * 覆盖了冷却时长的技能包装。
     * <p>
     * 当 JSON 里写了 cooldown_ticks 时，用这个包装替换技能自身的默认冷却，释放逻辑保持原样。
     *
     * @param delegate      被包装的技能
     * @param cooldownTicks JSON 里配置的冷却时长，单位为游戏刻
     */
    private record FixedCooldownAbility(MorphAbility delegate, int cooldownTicks) implements MorphAbility {

        /**
         * 释放技能。
         *
         * @param player 释放技能的玩家
         * @return 被包装技能的释放结果
         */
        @Override
        public boolean use(ServerPlayer player) {
            return this.delegate.use(player);
        }
    }
}
