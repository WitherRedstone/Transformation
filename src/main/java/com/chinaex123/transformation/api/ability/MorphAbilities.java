package com.chinaex123.transformation.api.ability;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.MorphDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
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
            MorphAbility base = handler.create(new AbilityParams(spec.params()));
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
        level.explode(player, player.getX(), player.getY(), player.getZ(), power, fire, interaction);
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
