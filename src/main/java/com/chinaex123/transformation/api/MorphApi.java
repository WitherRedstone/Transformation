package com.chinaex123.transformation.api;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.api.ability.MorphAbilities;
import com.chinaex123.transformation.api.ability.MorphAbility;
import com.chinaex123.transformation.config.ModCommonConfig;
import com.chinaex123.transformation.data.PlayerMorphData;
import com.chinaex123.transformation.init.MorphAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * 化形模组对外 API 门面。
 * <p>
 * 统一对外提供形变定义的查询、玩家形变进度的读取、收录解锁、收藏切换、
 * 形变与取消形变、代价判定以及属性刷新。
 * 通过玩家附件与形变注册表统一读写，并结合数据缺失、定义失效、未收录与代价不足等边界情况决定操作结果。
 * 修改数据的操作一律在服务端调用并传入服务端玩家，只读查询方法客户端与服务端通用。
 */
public final class MorphApi {

    /** 攻击生物后同类生物重新主动攻击的持续时间，单位为游戏刻。 */
    private static final long HOSTILITY_DURATION = 300L;

    private MorphApi() {
    }

    /**
     * 标记玩家进入形变敌意状态。
     * <p>
     * 玩家主动攻击生物后调用，按当前游戏时间加上 HOSTILITY_DURATION 写入敌意截止时间，
     * 持续 15 秒；期间同类生物不再无视该玩家。
     *
     * @param player 玩家实例
     */
    public static void markHostility(Player player) {
        Level level = player.level();
        data(player).setHostilityUntil(level.getGameTime() + HOSTILITY_DURATION);
    }

    /**
     * 判断玩家是否仍处于形变敌意状态。
     * <p>
     * 比较记录的敌意截止时间与当前游戏时间，未到截止时间时返回 true。
     *
     * @param player 玩家实例
     * @return 敌意未结束返回 true，否则返回 false
     */
    public static boolean isHostile(Player player) {
        Level level = player.level();
        return data(player).hostilityUntil() > level.getGameTime();
    }

    /**
     * 读取玩家的形变进度数据。
     * <p>
     * 数据不存在时自动创建默认空数据并挂到玩家身上，因此返回值不会为 null。
     *
     * @param player 玩家实例
     * @return 该玩家的形变进度数据
     */
    public static PlayerMorphData data(Player player) {
        return player.getData(MorphAttachments.PLAYER_MORPH);
    }

    /**
     * 判断玩家是否已收录指定形变。
     * <p>
     * 配置关闭了击杀解锁要求时视为全部已收录，直接返回 true。
     *
     * @param player  玩家实例
     * @param morphId 形变 id
     * @return 已收录返回 true，未收录返回 false
     */
    public static boolean isUnlocked(Player player, ResourceLocation morphId) {
        return !ModCommonConfig.REQUIRE_KILL_TO_UNLOCK.get() || data(player).isUnlocked(morphId);
    }

    /**
     * 判断玩家是否收藏了指定形变。
     * <p>
     * 只读取收藏标记，不额外校验是否已收录。
     *
     * @param player  玩家实例
     * @param morphId 形变 id
     * @return 已收藏返回 true，否则返回 false
     */
    public static boolean isFavorite(Player player, ResourceLocation morphId) {
        return data(player).isFavorite(morphId);
    }

    /**
     * 获取玩家当前的形变 id。
     * <p>
     * 返回空表示玩家正处于人类形态。
     *
     * @param player 玩家实例
     * @return 当前形变 id，人类形态时为空
     */
    public static Optional<ResourceLocation> currentMorphId(Player player) {
        return data(player).currentMorph();
    }

    /**
     * 获取玩家当前形变的定义。
     * <p>
     * 玩家未处于形变状态，或已形变但定义在数据包重载后失效时返回空。
     *
     * @param player 玩家实例
     * @return 当前形变定义，取不到时为空
     */
    public static Optional<MorphDefinition> currentDefinition(Player player) {
        return data(player).currentMorph().flatMap(id -> MorphRegistry.get(player.level(), id));
    }

    /**
     * 按 id 查询形变定义。
     * <p>
     * 直接转交 MorphRegistry 查询，服务端可直接把世界实例作为注册表访问器传入。
     *
     * @param access  注册表访问器，服务端可直接传世界实例
     * @param morphId 形变 id
     * @return 形变定义，不存在时为空
     */
    public static Optional<MorphDefinition> definition(RegistryAccess access, ResourceLocation morphId) {
        return MorphRegistry.get(access, morphId);
    }

    /**
     * 获取全部形变定义。
     * <p>
     * 结果按 id 字典序排序，保证界面展示顺序稳定。
     *
     * @param access 注册表访问器
     * @return 排序后的形变定义列表，无定义时为空列表
     */
    public static List<MorphDefinition> allDefinitions(RegistryAccess access) {
        return MorphRegistry.all(access);
    }

    /**
     * 查询某种实体类型对应的形变 id。
     * <p>
     * 转交 MorphRegistry 按实体类型查找基础形变定义，不考虑实体变体状态。
     *
     * @param access 注册表访问器
     * @param type   实体类型
     * @return 对应的形变 id，未配置对应形变时为空
     */
    public static Optional<ResourceLocation> morphIdFor(RegistryAccess access, EntityType<?> type) {
        return MorphRegistry.morphIdForEntity(access, type);
    }

    /**
     * 按实体实际状态查询对应的形变 id。
     * <p>
     * 用于击杀收录：同一实体类型的变体会按实体 NBT 匹配，例如闪电苦力怕匹配变体定义，
     * 普通苦力怕匹配基础定义；没有命中变体时回退基础定义。
     *
     * @param access 注册表访问器
     * @param entity 实体实例
     * @return 对应的形变 id，未配置对应形变时为空
     */
    public static Optional<ResourceLocation> morphIdFor(RegistryAccess access, LivingEntity entity) {
        return MorphRegistry.morphIdForEntity(access, entity);
    }

    /**
     * 解析形变定义对应的实体类型。
     * <p>
     * 数据包里引用了不存在的实体时返回空，调用方需要自行判空。
     *
     * @param definition 形变定义
     * @return 实体类型，解析失败时为空
     */
    public static Optional<EntityType<?>> entityType(MorphDefinition definition) {
        return Optional.ofNullable(definition.entityType());
    }

    /**
     * 判断该玩家形变时是否需要结算代价。
     * <p>
     * 配置关闭了代价消耗，或玩家处于创造模式时返回 false。
     *
     * @param player 玩家实例
     * @return 需要结算代价返回 true，否则返回 false
     */
    public static boolean costsApplyTo(Player player) {
        return ModCommonConfig.ENABLE_COSTS.get() && !player.isCreative();
    }

    /**
     * 判断玩家当前是否付得起这次形变的全部代价。
     * <p>
     * 无需消耗时恒为 true；需要消耗时逐项检查，任意一项不满足即返回 false。
     *
     * @param player     玩家实例
     * @param definition 目标形变定义
     * @return 全部代价项都付得起返回 true，否则返回 false
     */
    public static boolean canAfford(Player player, MorphDefinition definition) {
        if (!costsApplyTo(player)) {
            return true;
        }
        for (MorphCost cost : definition.costs()) {
            if (!cost.canAfford(player)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 收集玩家当前付不起的代价项，供界面提示使用。
     * <p>
     * 无需消耗，或所有代价项都付得起时返回空列表。
     *
     * @param player     玩家实例
     * @param definition 目标形变定义
     * @return 付不起的代价项列表
     */
    public static List<MorphCost> missingCosts(Player player, MorphDefinition definition) {
        if (!costsApplyTo(player)) {
            return List.of();
        }
        List<MorphCost> missing = new ArrayList<>();
        for (MorphCost cost : definition.costs()) {
            if (!cost.canAfford(player)) {
                missing.add(cost);
            }
        }
        return missing;
    }

    /**
     * 解析形变所属的分类。
     * <p>
     * 数据包显式写了 category 就以它为准，否则按探测实体是否敌对自动归类。
     *
     * @param definition 形变定义
     * @param probe      探测用实体实例，客户端传预览体，服务端可传临时创建的实体，为 null 时归为生物
     * @return 形变分类
     */
    public static MorphCategory categoryOf(MorphDefinition definition, @Nullable Entity probe) {
        return definition.category().orElseGet(() -> defaultCategory(probe));
    }

    /**
     * 默认分类规则。
     * <p>
     * 命中 c:bosses 标签的实体归为 Boss，
     * 其余实现 Enemy 接口的实体归为怪物，剩下的归为生物。Boss 判定优先于 Enemy。
     *
     * @param probe 探测用实体实例，可为 null
     * @return 形变分类，探测实体为 null 时归为生物
     */
    public static MorphCategory defaultCategory(@Nullable Entity probe) {
        if (probe != null && probe.getType().is(Tags.EntityTypes.BOSSES)) {
            return MorphCategory.BOSS;
        }
        return probe instanceof Enemy ? MorphCategory.MONSTER : MorphCategory.ANIMAL;
    }

    /**
     * 临时创建一个实体实例，用于分类判定与界面预览。
     * <p>
     * 实体不会被加入世界，调用方用完丢弃即可，客户端与服务端均可调用；
     * 类型无法创建或创建过程抛出异常时记一条警告并返回 null。
     *
     * @param type  要创建的实体类型
     * @param level 用于创建实体的世界实例
     * @return 创建成功的生物实体，类型无法创建或创建过程抛出异常时返回 null
     */
    @Nullable
    public static LivingEntity createProbeEntity(EntityType<?> type, Level level) {
        try {
            Entity entity = type.create(level);
            if (entity instanceof LivingEntity living) {
                return living;
            }
        } catch (Exception e) {
            Transformation.LOGGER.warn("Failed to create probe entity for {}", type);
        }
        return null;
    }

    /**
     * 收录一个形变。
     * <p>
     * 玩家击杀对应生物时调用，收录成功后会同步进度数据到客户端。
     *
     * @param player  服务端玩家
     * @param morphId 形变 id
     * @return 本次是新收录返回 true，之前已收录过返回 false
     */
    public static boolean unlock(ServerPlayer player, ResourceLocation morphId) {
        PlayerMorphData data = data(player);
        if (!data.unlock(morphId)) {
            return false;
        }
        sync(player);
        return true;
    }

    /**
     * 记录一次击杀并同步到客户端。
     * <p>
     * 击杀计数按形变 id 累计，与是否首次收录无关；每次击杀都会更新并同步。
     *
     * @param player  服务端玩家
     * @param morphId 形变 id
     * @return 累加后的击杀次数
     */
    public static int recordKill(ServerPlayer player, ResourceLocation morphId) {
        PlayerMorphData data = data(player);
        int count = data.incrementKill(morphId);
        sync(player);
        return count;
    }

    /**
     * 读取某个形变对应生物的击杀计数。
     * <p>
     * 直接读取玩家进度数据里按形变 id 累计的次数，客户端与服务端通用。
     *
     * @param player  玩家实例，客户端与服务端通用
     * @param morphId 形变 id
     * @return 击杀次数，从未击杀过返回 0
     */
    public static int killCount(Player player, ResourceLocation morphId) {
        return data(player).killCount(morphId);
    }

    /**
     * 切换某个形变的收藏状态。
     * <p>
     * 只有定义存在且已收录的形变才能收藏，条件不满足时不做任何改动；
     * 切换结果会同步到客户端。
     *
     * @param player  服务端玩家
     * @param morphId 形变 id
     * @return 操作后的收藏状态，形变未收录或定义不存在时返回 false
     */
    public static boolean toggleFavorite(ServerPlayer player, ResourceLocation morphId) {
        if (MorphRegistry.get(player.level(), morphId).isEmpty()) {
            return false;
        }
        PlayerMorphData data = data(player);
        if (!isUnlocked(player, morphId)) {
            return false;
        }
        boolean next = !data.isFavorite(morphId);
        data.setFavorite(morphId, next);
        sync(player);
        return next;
    }

    /**
     * 判断玩家当前能否形变为指定形变。
     * <p>
     * 创造模式无需收录即可直接形变，图鉴里点任意有定义的生物都行；
     * 其余玩家需要已收录，或配置关闭了击杀解锁要求。
     *
     * @param player  玩家实例
     * @param morphId 形变 id
     * @return 可以形变返回 true，否则返回 false
     */
    public static boolean canMorphTo(Player player, ResourceLocation morphId) {
        return player.isCreative() || isUnlocked(player, morphId);
    }

    /**
     * 尝试形变为指定生物。
     * <p>
     * 目标就是当前形态时等价于取消形变。定义不存在、未收录或代价不足时
     * 给玩家发送提示并返回 false。校验通过后扣除代价（创造模式跳过扣除），
     * 再切换形态、应用属性并同步数据。
     *
     * @param player  服务端玩家
     * @param morphId 目标形变 id
     * @return 形变成功（含等价于取消形变）返回 true，否则返回 false
     */
    public static boolean transform(ServerPlayer player, ResourceLocation morphId) {
        PlayerMorphData data = data(player);
        if (data.currentMorph().filter(morphId::equals).isPresent()) {
            return resetMorph(player);
        }
        MorphDefinition definition = MorphRegistry.get(player.level(), morphId).orElse(null);
        if (definition == null || definition.entityType() == null) {
            fail(player, Component.translatable("transformation.message.unknown_morph"));
            return false;
        }
        if (!canMorphTo(player, morphId)) {
            fail(player, Component.translatable("transformation.message.not_unlocked"));
            return false;
        }
        List<MorphCost> costs = costsApplyTo(player) ? definition.costs() : List.of();
        for (MorphCost cost : costs) {
            if (!cost.canAfford(player)) {
                fail(player, Component.translatable("transformation.message.cannot_afford", cost.describe()));
                return false;
            }
        }
        for (MorphCost cost : costs) {
            cost.consume(player);
        }
        data.setCurrentMorph(morphId);
        data.setAmbientSoundChance(0);
        MorphAbilities.resetGoatState(player);
        sync(player);
        MorphAttributes.applyForMorph(player, definition.entityType(), definition.variant().orElse(null),
                definition.attributes());
        syncAirSupply(player);
        player.refreshDimensions();
        player.displayClientMessage(Component.translatable("transformation.message.transformed",
                definition.displayName(Objects.requireNonNull(definition.entityType()))).withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    /**
     * 取消形变。
     * <p>
     * 恢复人类形态并移除形变属性修饰符，同步进度并向玩家提示。
     *
     * @param player 服务端玩家
     * @return 取消成功返回 true，玩家本就是人类形态时返回 false
     */
    public static boolean resetMorph(ServerPlayer player) {
        PlayerMorphData data = data(player);
        if (data.currentMorph().isEmpty()) {
            return false;
        }
        data.setCurrentMorph(null);
        data.setAmbientSoundChance(0);
        MorphAbilities.resetGoatState(player);
        sync(player);
        MorphAttributes.remove(player);
        syncAirSupply(player);
        player.refreshDimensions();
        player.displayClientMessage(Component.translatable("transformation.message.reset").withStyle(ChatFormatting.GRAY), true);
        return true;
    }

    /**
     * 重新校验并同步当前形态的属性修饰符。
     * <p>
     * 登录与重生后调用，数据包重载后也应调用。
     * 当前形态的定义已失效时自动取消形变，只清掉失效的当前形态，
     * 已收录与收藏记录保留，数据包补回后不会丢失进度。
     *
     * @param player 服务端玩家
     */
    public static void refresh(ServerPlayer player) {
        PlayerMorphData data = data(player);
        Optional<ResourceLocation> current = data.currentMorph();
        if (current.isPresent()) {
            MorphDefinition definition = MorphRegistry.get(player.level(), current.get()).orElse(null);
            if (definition == null || definition.entityType() == null) {
                data.setCurrentMorph(null);
                sync(player);
                MorphAttributes.remove(player);
                syncAirSupply(player);
                player.refreshDimensions();
                return;
            }
            MorphAttributes.applyForMorph(player, definition.entityType(), definition.variant().orElse(null),
                    definition.attributes());
            syncAirSupply(player);
            player.refreshDimensions();
        } else {
            MorphAttributes.remove(player);
            syncAirSupply(player);
            player.refreshDimensions();
        }
    }

    /**
     * 形变切换后把氧气值回满。
     * <p>
     * 形变沿用玩家默认的 300 点氧气上限（陆地每刻耗 1 点，约 15 秒干涸），
     * 切换、取消、刷新形态时统一回满，避免残留上一个形态的干涸氧气值让界面显示异常。
     *
     * @param player 服务端玩家
     */
    private static void syncAirSupply(ServerPlayer player) {
        player.setAirSupply(player.getMaxAirSupply());
    }

    /**
     * 释放当前形变生物的技能。
     * <p>
     * 玩家未形变或当前形态没有登记技能时不做任何事；
     * 技能冷却中给出剩余秒数提示；释放成功后按技能的冷却时长进入冷却。
     *
     * @param player 服务端玩家
     * @return 技能成功释放返回 true，否则返回 false
     */
    public static boolean useAbility(ServerPlayer player) {
        MorphDefinition definition = currentDefinition(player).orElse(null);
        if (definition == null || definition.entityType() == null) {
            return false;
        }
        MorphAbility ability = MorphAbilities.resolve(definition);
        if (ability == null) {
            player.displayClientMessage(Component.translatable("transformation.ability.none")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        PlayerMorphData data = data(player);
        long now = player.level().getGameTime();
        if (data.abilityReadyAt() > now) {
            long remainTicks = data.abilityReadyAt() - now;
            long seconds = (remainTicks + 19L) / 20L;
            player.displayClientMessage(Component.translatable("transformation.ability.cooldown", seconds)
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!ability.use(player)) {
            return false;
        }
        data.setAbilityReadyAt(now + ability.cooldownTicks());
        return true;
    }

    /**
     * 触发进度数据的附件同步。
     * <p>
     * 修改可变数据后调用，把服务端数据发往客户端。
     *
     * @param player 服务端玩家
     */
    public static void sync(ServerPlayer player) {
        player.syncData(MorphAttachments.PLAYER_MORPH);
    }

    /**
     * 向玩家发送红色失败提示，仅在动作栏显示。
     * <p>
     * 先复制提示文本再套用红色样式，避免改动传入的原始组件。
     *
     * @param player  服务端玩家
     * @param message 提示文本
     */
    private static void fail(ServerPlayer player, Component message) {
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), true);
    }

    /**
     * 获取便于外部遍历的只读索引。
     * <p>
     * 直接转交 MorphRegistry 返回实体类型到形变 id 的映射，无数据时为空映射。
     *
     * @param access 注册表访问器
     * @return 实体类型到形变 id 的映射，无数据时为空映射
     */
    public static Map<EntityType<?>, ResourceLocation> byEntity(RegistryAccess access) {
        return MorphRegistry.indexByEntity(access);
    }

    /**
     * 获取当前形变定义的注册表。
     * <p>
     * 数据包尚未加载或维度不含该注册表时返回空。
     *
     * @param access 注册表访问器
     * @return 形变定义注册表，取不到时为空
     */
    public static Optional<Registry<MorphDefinition>> registry(RegistryAccess access) {
        return MorphRegistry.registry(access);
    }
}
