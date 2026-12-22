package com.chinaex123.transformation.api.ability;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.MorphApi;
import com.chinaex123.transformation.api.MorphDefinition;
import com.chinaex123.transformation.api.MorphTraits;
import com.chinaex123.transformation.init.MODBlockTags;
import com.chinaex123.transformation.network.S2CGoatStatePayload;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.*;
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
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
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
 * 技能只在服务端调用，冷却由 MorphApi 统一记录。
 */
public final class MorphAbilities {

    /** 技能 id 到处理器的映射，对应 JSON ability.type。 */
    private static final Map<String, AbilityHandler> HANDLERS = new ConcurrentHashMap<>();

    /** 生物类型到技能的旧映射，供未写 ability 字段的定义回退与他人按类型登记。 */
    private static final Map<EntityType<?>, MorphAbility> TYPE_ABILITIES = new ConcurrentHashMap<>();

    /** 已经提示过的未知技能 id，避免同一份错误配置反复刷日志。 */
    private static final Set<String> WARNED_UNKNOWN_IDS = ConcurrentHashMap.newKeySet();

    /** 玩家 uuid 到当前山羊冲撞状态的映射，仅服务端运行期使用。 */
    private static final Map<UUID, GoatCharge> GOAT_CHARGES = new ConcurrentHashMap<>();

    /** 玩家 uuid 到当前剩余山羊角数量的映射，仅服务端运行期使用。 */
    private static final Map<UUID, Integer> GOAT_HORNS = new ConcurrentHashMap<>();

    /** 玩家 uuid 到嗅探挖掘完成刻的映射，仅服务端运行期使用。 */
    private static final Map<UUID, Long> SNIFF_DIGS = new ConcurrentHashMap<>();

    /**
     * 玩家实体 id 到嗅探开始刻的映射，服务端与客户端各自维护，供 travel 注入锁住移动。
     * <p>
     * 服务端写 gameTime、客户端写本地 tickCount，读取时按当前所在端取对应时间基准；
     * 超过 SNIFF_DIG_TICKS 自动失效，避免漏清理后永久锁死移动。
     */
    private static final Map<Integer, Long> SNIFFING_PLAYERS = new ConcurrentHashMap<>();

    /** 客户端收到嗅探同步包时登记本地开始刻。 */
    public static void markClientSniff(int playerId, long clientTick) {
        SNIFFING_PLAYERS.put(playerId, clientTick);
    }

    /** 判断玩家当前是否处于嗅探动画中，服务端与客户端均可调用。 */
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

    /** 一次冲撞的运行期状态。 */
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
     * 同 id 重复注册时后注册的覆盖先前的。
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
     * 仅在形变定义没有写 ability 字段时生效，同类型重复注册时后注册的覆盖先前的。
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
     * id 为 none 返回 null，id 未登记时打印一次警告并返回 null；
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
     * 只做存在性判断，不创建技能实例，供界面提示与外部查询使用。
     *
     * @param definition 形变定义，可为 null
     * @return 有可用技能返回 true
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
     * @return 登记返回 true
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
     *
     * @param id 未登记的技能 id
     */
    private static void warnUnknown(String id) {
        if (WARNED_UNKNOWN_IDS.add(id)) {
            Transformation.LOGGER.warn("Unknown morph ability '{}' ignored (available: {})", id, supportedAbilityIds());
        }
    }

    /**
     * 注册模组内置技能处理器。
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
        registerHandler("blaze_fireball", params -> new SimpleAbility(30, MorphAbilities::blazeShoot));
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

        // 没有在 JSON 里写 ability 的生物按类型回退到这些默认技能
        TYPE_ABILITIES.put(EntityType.CREEPER, new SimpleAbility(200, MorphAbilities::creeperExplode));
        TYPE_ABILITIES.put(EntityType.ENDERMAN, new SimpleAbility(40, MorphAbilities::endermanTeleport));
        TYPE_ABILITIES.put(EntityType.ENDERMITE, new SimpleAbility(80, MorphAbilities::endermiteTeleport));
        TYPE_ABILITIES.put(EntityType.BLAZE, new SimpleAbility(30, MorphAbilities::blazeShoot));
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
     *
     * @param player 玩家
     */
    public static void resetGoatState(ServerPlayer player) {
        GOAT_CHARGES.remove(player.getUUID());
        SNIFF_DIGS.remove(player.getUUID());
        SNIFFING_PLAYERS.remove(player.getId());
        syncGoatHorns(player, initialGoatHorns(player));
    }

    /**
     * 把指定角数同步给客户端假实体渲染。
     *
     * @param player 玩家
     * @param horns  剩余角数
     */
    public static void syncGoatHorns(ServerPlayer player, int horns) {
        GOAT_HORNS.put(player.getUUID(), horns);
        PacketDistributor.sendToPlayer(player, new S2CGoatStatePayload(player.getId(), horns));
    }

    /** 服务端停止时清理运行期冲撞与角数状态。 */
    public static void clearRuntimeState() {
        GOAT_CHARGES.clear();
        GOAT_HORNS.clear();
        SNIFF_DIGS.clear();
        SNIFFING_PLAYERS.clear();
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
     *
     * @param player 释放技能的玩家
     * @param range  最远瞬移距离，单位为格
     * @return 始终成功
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
     *
     * @param player          释放技能的玩家
     * @param horizontalRange 水平方向最大偏移，单位为格
     * @param verticalRange   竖直方向最大偏移，单位为格
     * @param attempts        最多尝试的安全落点次数
     * @return 成功瞬移返回 true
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
     * 烈焰人技能，朝视线方向发射一颗小火球。
     *
     * @param player 释放技能的玩家
     * @return 始终成功
     */
    private static boolean blazeShoot(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        SmallFireball fireball = new SmallFireball(level, player, look);
        fireball.setPos(player.getX() + look.x * 0.6D, player.getEyeY() - 0.1D + look.y * 0.6D, player.getZ() + look.z * 0.6D);
        level.addFreshEntity(fireball);
        playAt(level, player, SoundEvents.BLAZE_SHOOT, 2.0F, 1.0F);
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
     *
     * @param player 释放技能的玩家
     * @param count  最多生成的尖牙数量
     * @return 至少生成一枚尖牙返回 true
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
     * @return 成功剪毛返回 true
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
     * @return 开始嗅探返回 true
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
     * @return 至少施加成功一个效果返回 true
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
     *
     * @param target  目标生物
     * @param effects 效果列表
     * @return 至少施加成功一个效果返回 true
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
     * @return 成功给予物品返回 true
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
     * @return 成功掉落返回 true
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
         * @return 技能内部判定释放成功返回 true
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
