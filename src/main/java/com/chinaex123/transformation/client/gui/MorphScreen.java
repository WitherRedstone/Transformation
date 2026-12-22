package com.chinaex123.transformation.client.gui;

import com.chinaex123.transformation.api.*;
import com.chinaex123.transformation.api.ability.AbilitySpec;
import com.chinaex123.transformation.api.ability.MorphAbilities;
import com.chinaex123.transformation.client.MorphKeys;
import com.chinaex123.transformation.client.render.EntityDummyPool;
import com.chinaex123.transformation.client.render.EntityPreviewRenderer;
import com.chinaex123.transformation.config.MorphConfig;
import com.chinaex123.transformation.data.PlayerMorphData;
import com.chinaex123.transformation.network.C2SFavoritePayload;
import com.chinaex123.transformation.network.C2STransformPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * 形变与图鉴主界面，按 O 键打开。
 * <p>
 * 顶部两个页签为形变与图鉴，左侧分类按钮为生物与怪物，形变页在怪物下方多一个收藏。
 * 右侧是 5 列卡片网格，每页显示 3 行，支持滚轮按行滚动和拖动滚动条。
 * 卡片显示生物模型、名字与血量，左键形变，当前形态再点取消，右键切换收藏。
 * 所有边框、底板与图标都来自 GuiTextures 贴图。
 */
public class MorphScreen extends Screen {

    /** 形变页签相对面板左上角的横坐标。 */
    private static final int TAB_MORPH_X = 84;

    /** 图鉴页签相对面板左上角的横坐标。 */
    private static final int TAB_BESTIARY_X = 160;

    /** 顶部页签相对面板左上角的纵坐标。 */
    private static final int TAB_Y = 6;

    /** 关闭按钮的横坐标，按面板右边缘计算。 */
    private static final int CLOSE_X = GuiTextures.PANEL_W - 20;
    /** 关闭按钮的纵坐标。 */
    private static final int CLOSE_Y = 10;

    /** 左侧分类按钮的横坐标。 */
    private static final int SIDE_X = 8;
    /** 左侧分类按钮的起始纵坐标。 */
    private static final int SIDE_Y = 34;
    /** 左侧分类按钮之间的纵向间距。 */
    private static final int SIDE_STEP = 22;

    /** 卡片网格相对面板左上角的横坐标。 */
    private static final int GRID_X = 90;
    /** 卡片网格相对面板左上角的纵坐标。 */
    private static final int GRID_Y = 34;

    /** 每行显示的卡片数量。 */
    private static final int COLS = 5;
    /** 每页显示的行数。 */
    private static final int VISIBLE_ROWS = 3;

    /** 卡片网格总高度，由可见行数与卡片间距算出。 */
    private static final int GRID_H = VISIBLE_ROWS * GuiTextures.CARD_H + (VISIBLE_ROWS - 1) * GuiTextures.CARD_GAP;

    /** 滚动条相对面板左上角的横坐标。 */
    private static final int SCROLL_X = GuiTextures.PANEL_W - 10;
    /** 滚动条相对面板左上角的纵坐标。 */
    private static final int SCROLL_Y = GRID_Y;

    /** 卡片内模型预览区域的上边界。 */
    private static final int CARD_PREVIEW_TOP = 3;
    /** 卡片内模型预览区域的下边界。 */
    private static final int CARD_PREVIEW_BOTTOM = 28;
    /** 卡片内名字文本的纵坐标。 */
    private static final int CARD_NAME_Y = 29;
    /** 卡片内血量文本的纵坐标。 */
    private static final int CARD_HEART_Y = 39;

    /**
     * 卡片数据，一个条目对应网格里的一张卡。
     *
     * @param morphId    形变 id，未收录的图鉴生物用实体 id 代替
     * @param definition 形变定义，图鉴里没有定义的生物为 null
     * @param entityType 用于模型预览与本地化名的实体类型
     * @param preview    预览假实体，不适合展示的生物为 null
     * @param name       卡片上显示的生物名字
     * @param unlocked   卡片是否按已解锁渲染并可点击形变，创造模式下未收录但有定义的生物也为 true
     * @param collected  是否真正收录过，击杀解锁或配置关闭击杀要求，收藏与已收录提示以它为准
     * @param favorite   是否收藏，只有已收录的形变才可能为 true
     * @param current    是否是玩家当前形态
     */
    private record CardEntry(
            ResourceLocation morphId,
            @Nullable MorphDefinition definition,
            EntityType<?> entityType,
            @Nullable LivingEntity preview,
            Component name,
            boolean unlocked,
            boolean collected,
            boolean favorite,
            boolean current
    ) {
    }

    /** 卡片预览缓存，键为形变 id（有定义的卡片）或 entity:实体 id（无定义的图鉴卡片）。 */
    private final Map<String, LivingEntity> previews = new HashMap<>();

    /** 实体类型到其全部形变定义的索引，基础形态在前、变体按 id 升序。 */
    private final Map<EntityType<?>, List<Map.Entry<ResourceLocation, MorphDefinition>>> defsByEntity = new IdentityHashMap<>();

    /** 上次关闭界面时的页签、分类与滚动位置，重新打开时恢复。 */
    private static MorphTab savedTab = MorphTab.MORPH;
    private static SideTab savedSide = SideTab.ANIMAL;
    private static int savedScrollRow;

    /** 形变 id 到定义的本地缓存，随注册表刷新一并重建。 */
    private final Map<ResourceLocation, MorphDefinition> definitions = new HashMap<>();

    /** 当前页签与分类下待渲染的卡片条目。 */
    private final List<CardEntry> entries = new ArrayList<>();

    /** 正在选择变体的实体类型，null 表示主列表；非 null 时卡片网格列出该实体的全部形变。 */
    @Nullable
    private EntityType<?> variantOf;

    /** 进入变体选择前的滚动行，返回主列表时恢复。 */
    private int variantReturnScroll;

    /** 最近一次主列表统计，变体选择界面沿用，避免按钮计数在子界面里跳动。 */
    private int lastAnimalCount;
    private int lastMonsterCount;
    private int lastBossCount;
    private int lastFavoriteCount;

    private MorphTab tab = MorphTab.MORPH;
    private SideTab side = SideTab.ANIMAL;
    private int scrollRow;

    /** 是否正在按住拖动滚动条。 */
    private boolean draggingScrollbar;

    /** 界面状态签名，只有变化时才重建卡片列表。 */
    private String stateSignature = "";

    /** 主面板在屏幕上的左上角坐标。 */
    private int panelLeft;
    private int panelTop;

    /** 页签与侧栏按钮，保存引用以便更新选中态与计数后缀。 */
    private TexturedButton morphTabButton;
    private TexturedButton bestiaryTabButton;
    private TexturedButton animalButton;
    private TexturedButton monsterButton;
    private TexturedButton bossButton;
    private TexturedButton favoriteButton;

    /** 变体选择界面的返回按钮，只在进入变体子界面时显示。 */
    private TexturedButton backButton;

    /**
     * 创建形变与图鉴界面。
     * <p>
     * 标题取 transformation.gui.title 的本地化文本。
     */
    public MorphScreen() {
        super(Component.translatable("transformation.gui.title"));
        this.tab = savedTab;
        this.side = savedSide;
        if (this.tab == MorphTab.BESTIARY && this.side == SideTab.FAVORITES) {
            this.side = SideTab.ANIMAL;
        }
        this.scrollRow = Math.max(0, savedScrollRow);
    }

    /**
     * 记录当前页签、分类与滚动位置，关闭后重新打开时恢复到当前位置。
     */
    private void rememberState() {
        savedTab = this.tab;
        savedSide = this.side;
        savedScrollRow = this.scrollRow;
    }

    /**
     * 界面移除时保存当前浏览位置。
     */
    @Override
    public void removed() {
        this.rememberState();
        super.removed();
    }

    // 初始化与状态刷新

    /**
     * 初始化界面布局与控件。
     * <p>
     * 面板居中显示，依次创建顶部页签、关闭按钮与左侧分类按钮，
     * 随后加载形变定义并按当前状态构建卡片列表。
     */
    @Override
    protected void init() {
        this.panelLeft = (this.width - GuiTextures.PANEL_W) / 2;
        this.panelTop = (this.height - GuiTextures.PANEL_H) / 2;

        this.morphTabButton = this.addRenderableWidget(new TexturedButton(
                this.panelLeft + TAB_MORPH_X, this.panelTop + TAB_Y, GuiTextures.TAB_W, GuiTextures.TAB_H,
                GuiTextures.TAB_NORMAL, GuiTextures.TAB_HOVER, GuiTextures.TAB_SELECTED, MorphTab.MORPH.label())
                .onClick((button, mouseButton) -> this.switchTab(MorphTab.MORPH)));
        this.bestiaryTabButton = this.addRenderableWidget(new TexturedButton(
                this.panelLeft + TAB_BESTIARY_X, this.panelTop + TAB_Y, GuiTextures.TAB_W, GuiTextures.TAB_H,
                GuiTextures.TAB_NORMAL, GuiTextures.TAB_HOVER, GuiTextures.TAB_SELECTED, MorphTab.BESTIARY.label())
                .onClick((button, mouseButton) -> this.switchTab(MorphTab.BESTIARY)));
        this.addRenderableWidget(new TexturedButton(
                this.panelLeft + CLOSE_X, this.panelTop + CLOSE_Y, GuiTextures.CLOSE_SIZE, GuiTextures.CLOSE_SIZE,
                GuiTextures.CLOSE_NORMAL, GuiTextures.CLOSE_HOVER, null, Component.empty())
                .onClick((button, mouseButton) -> this.onClose()));

        this.backButton = this.addRenderableWidget(new TexturedButton(
                this.panelLeft + 8, this.panelTop + TAB_Y, GuiTextures.TAB_W, GuiTextures.TAB_H,
                GuiTextures.TAB_NORMAL, GuiTextures.TAB_HOVER, null,
                Component.translatable("transformation.gui.back"))
                .onClick((button, mouseButton) -> this.exitVariantSelection()));
        this.backButton.visible = false;

        this.animalButton = this.addRenderableWidget(this.createSideButton(SideTab.ANIMAL, 0));
        this.monsterButton = this.addRenderableWidget(this.createSideButton(SideTab.MONSTER, 1));
        this.bossButton = this.addRenderableWidget(this.createSideButton(SideTab.BOSS, 2));
        this.favoriteButton = this.addRenderableWidget(this.createSideButton(SideTab.FAVORITES, 3));

        this.reloadDefinitions();
        this.stateSignature = this.computeStateSignature();
        this.rebuildEntries();
    }

    /**
     * 创建一个左侧分类按钮。
     *
     * @param target 按钮对应的分类
     * @param index  按钮序号，决定纵向位置
     * @return 已绑定点击切换回调的按钮
     */
    private TexturedButton createSideButton(SideTab target, int index) {
        return new TexturedButton(
                this.panelLeft + SIDE_X, this.panelTop + SIDE_Y + index * SIDE_STEP, GuiTextures.SIDE_W, GuiTextures.SIDE_H,
                GuiTextures.SIDE_NORMAL, GuiTextures.SIDE_HOVER, GuiTextures.SIDE_SELECTED, target.label())
                .onClick((button, mouseButton) -> this.switchSide(target));
    }

    /**
     * 每帧 tick，检查玩家数据是否发生变化。
     */
    @Override
    public void tick() {
        super.tick();
        this.refreshIfChanged();
    }

    /**
     * 状态签名变化时重建卡片列表。
     * <p>
     * 避免每帧重建预览实体与条目，只有页签、分类、定义数量或玩家数据变动时才刷新。
     */
    private void refreshIfChanged() {
        String signature = this.computeStateSignature();
        if (!signature.equals(this.stateSignature)) {
            this.stateSignature = signature;
            this.rebuildEntries();
        }
    }

    /**
     * 计算当前界面状态的签名。
     * <p>
     * 包含页签、分类、定义数量、击杀解锁配置、当前形态、已收录与收藏集合；
     * 客户端尚未就绪时返回空串。
     *
     * @return 用于比较状态是否变化的字符串
     */
    private String computeStateSignature() {
        if (this.minecraft == null || this.minecraft.player == null || this.minecraft.level == null) {
            return "";
        }
        PlayerMorphData data = MorphApi.data(this.minecraft.player);
        int definitionCount = MorphRegistry.registry(this.minecraft.level.registryAccess()).map(registry -> registry.size()).orElse(0);
        String variantKey = this.variantOf == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(this.variantOf).toString();
        return this.tab + "|" + this.side + "|" + definitionCount + "|" + MorphConfig.REQUIRE_KILL_TO_UNLOCK.get()
                + "|" + data.currentMorph() + "|" + data.unlocked() + "|" + data.favorites() + "|" + variantKey;
    }

    /**
     * 从数据包注册表重新加载形变定义与实体索引。
     * <p>
     * 客户端或世界未就绪时只清空缓存后返回。
     */
    private void reloadDefinitions() {
        this.definitions.clear();
        this.defsByEntity.clear();
        this.previews.clear();
        if (this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        RegistryAccess access = this.minecraft.level.registryAccess();
        for (Map.Entry<ResourceLocation, MorphDefinition> entry : MorphRegistry.entries(access)) {
            this.definitions.put(entry.getKey(), entry.getValue());
            EntityType<?> type = entry.getValue().entityType();
            if (type != null) {
                this.defsByEntity.computeIfAbsent(type, key -> new ArrayList<>()).add(entry);
            }
        }
        for (List<Map.Entry<ResourceLocation, MorphDefinition>> list : this.defsByEntity.values()) {
            list.sort((a, b) -> {
                int va = a.getValue().hasVariant() ? 1 : 0;
                int vb = b.getValue().hasVariant() ? 1 : 0;
                if (va != vb) {
                    return Integer.compare(va, vb);
                }
                return a.getKey().compareTo(b.getKey());
            });
        }
    }

    /**
     * 取或创建用于卡片预览的假实体。
     * <p>
     * 结果按形变 id（有定义）或实体 id（无定义）缓存，同一实体的不同变体各自持有预览实体。
     *
     * @param morphId    形变 id，无定义的图鉴生物传 null
     * @param type       要预览的实体类型
     * @param definition 形变定义，无定义时传 null
     * @return 可渲染的假实体，跳过或创建失败时返回 null
     */
    @Nullable
    private LivingEntity previewFor(@Nullable ResourceLocation morphId, EntityType<?> type, @Nullable MorphDefinition definition) {
        String key = morphId != null ? morphId.toString() : "entity:" + BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (this.previews.containsKey(key)) {
            return this.previews.get(key);
        }
        LivingEntity preview = null;
        if (this.minecraft != null && type != EntityType.PLAYER && this.minecraft.level != null) {
            preview = EntityDummyPool.get(type, definition == null ? null : definition.variant().orElse(null), this.minecraft.level);
        }
        this.previews.put(key, preview);
        return preview;
    }

    /**
     * 为当前页签与当前分类重建卡片条目。
     * <p>
     * 形变页只列已收录的形变，图鉴页遍历所有实体类型并标记是否有定义；
     * 之后统计分类计数、修正滚动位置并更新按钮状态。
     */
    private void rebuildEntries() {
        this.entries.clear();
        if (this.minecraft == null || this.minecraft.player == null || this.minecraft.level == null) {
            return;
        }
        Player player = this.minecraft.player;
        RegistryAccess access = this.minecraft.level.registryAccess();
        PlayerMorphData data = MorphApi.data(player);
        boolean requireKill = MorphConfig.REQUIRE_KILL_TO_UNLOCK.get();
        // 创造模式只在图鉴页解锁未收录形变；形变页保持和生存模式一样，只显示已收录的
        boolean creativeBestiary = player.isCreative() && this.tab == MorphTab.BESTIARY;

        // 变体子界面：列出同一实体的全部形变，计数沿用主列表，避免切换时按钮数字跳动
        if (this.variantOf != null) {
            List<Map.Entry<ResourceLocation, MorphDefinition>> defs = this.defsByEntity.get(this.variantOf);
            if (defs != null) {
                for (Map.Entry<ResourceLocation, MorphDefinition> entry : defs) {
                    ResourceLocation morphId = entry.getKey();
                    MorphDefinition definition = entry.getValue();
                    LivingEntity preview = this.previewFor(morphId, this.variantOf, definition);
                    if (preview == null) {
                        continue;
                    }
                    boolean collected = !requireKill || data.isUnlocked(morphId);
                    boolean unlocked = collected || creativeBestiary;
                    boolean favorite = collected && data.isFavorite(morphId);
                    boolean current = unlocked && data.currentMorph().map(morphId::equals).orElse(false);
                    this.entries.add(new CardEntry(morphId, definition, this.variantOf, preview,
                            definition.displayName(this.variantOf), unlocked, collected, favorite, current));
                }
            }
            this.scrollRow = Mth.clamp(this.scrollRow, 0, this.maxScrollRow());
            if (this.maxScrollRow() <= 0) {
                this.draggingScrollbar = false;
            }
            this.updateButtonStates(this.lastAnimalCount, this.lastMonsterCount, this.lastBossCount, this.lastFavoriteCount);
            return;
        }

        int unlockedAnimals = 0;
        int unlockedMonsters = 0;
        int unlockedBosses = 0;
        int favoriteCount = 0;

        // 主列表按实体类型聚合：同一实体不论有多少形变都只显示一张基础形态卡，
        // 点击后进入变体选择子界面。计数也按实体去重，和卡片数量一致。
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type == EntityType.PLAYER) {
                continue;
            }
            List<Map.Entry<ResourceLocation, MorphDefinition>> defs = this.defsByEntity.get(type);
            if (defs == null) {
                defs = List.of();
            }
            if (defs.isEmpty()) {
                // 图鉴页仍展示没有形变定义的可预览生物；形变页只列已收录形变，跳过
                if (this.tab == MorphTab.MORPH || type.getCategory() == MobCategory.MISC) {
                    continue;
                }
                LivingEntity preview = this.previewFor(null, type, null);
                if (preview == null) {
                    continue;
                }
                MorphCategory category = MorphApi.defaultCategory(preview);
                if (category == MorphCategory.ANIMAL) {
                    unlockedAnimals++;
                } else if (category == MorphCategory.BOSS) {
                    unlockedBosses++;
                } else {
                    unlockedMonsters++;
                }
                if (this.side == SideTab.FAVORITES || !this.side.matches(category)) {
                    continue;
                }
                ResourceLocation cardId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                this.entries.add(new CardEntry(cardId, null, type, preview, type.getDescription(), false, false, false, false));
                continue;
            }

            Map.Entry<ResourceLocation, MorphDefinition> base = defs.getFirst();
            ResourceLocation morphId = base.getKey();
            MorphDefinition definition = base.getValue();
            LivingEntity preview = this.previewFor(morphId, type, definition);
            if (preview == null) {
                continue;
            }
            boolean anyUnlocked = false;
            boolean anyCollected = false;
            boolean anyFavorite = false;
            boolean anyCurrent = false;
            for (Map.Entry<ResourceLocation, MorphDefinition> candidate : defs) {
                ResourceLocation id = candidate.getKey();
                boolean collected = !requireKill || data.isUnlocked(id);
                boolean unlocked = collected || creativeBestiary;
                anyUnlocked |= unlocked;
                anyCollected |= collected;
                anyFavorite |= collected && data.isFavorite(id);
                anyCurrent |= unlocked && data.currentMorph().map(id::equals).orElse(false);
            }
            if (this.tab == MorphTab.MORPH && !anyUnlocked) {
                continue;
            }
            MorphCategory category = MorphApi.categoryOf(definition, preview);
            if (category == MorphCategory.ANIMAL) {
                unlockedAnimals++;
            } else if (category == MorphCategory.BOSS) {
                unlockedBosses++;
            } else {
                unlockedMonsters++;
            }
            if (anyFavorite) {
                favoriteCount++;
            }
            boolean favorite = this.tab == MorphTab.MORPH ? anyFavorite : anyCollected && anyFavorite;
            if (this.side == SideTab.FAVORITES) {
                if (!favorite) {
                    continue;
                }
            } else if (!this.side.matches(category)) {
                continue;
            }
            boolean unlocked = this.tab == MorphTab.MORPH || anyUnlocked;
            boolean collected = this.tab == MorphTab.MORPH || anyCollected;
            this.entries.add(new CardEntry(morphId, definition, type, preview,
                    definition.displayName(type), unlocked, collected, favorite, anyCurrent));
        }

        this.scrollRow = Mth.clamp(this.scrollRow, 0, this.maxScrollRow());
        if (this.maxScrollRow() <= 0) {
            this.draggingScrollbar = false;
        }
        this.lastAnimalCount = unlockedAnimals;
        this.lastMonsterCount = unlockedMonsters;
        this.lastBossCount = unlockedBosses;
        this.lastFavoriteCount = favoriteCount;
        this.updateButtonStates(unlockedAnimals, unlockedMonsters, unlockedBosses, favoriteCount);
        this.rememberState();
    }

    /**
     * 根据重建后的条目更新按钮选中态与计数后缀。
     * <p>
     * 收藏按钮只在形变页显示；从图鉴页切回且仍停留在收藏时回退到生物分类。
     *
     * @param animalCount  已收录的生物数量
     * @param monsterCount 已收录的怪物数量
     * @param bossCount    已收录的 Boss 数量
     * @param favoriteCount 收藏数量
     */
    private void updateButtonStates(int animalCount, int monsterCount, int bossCount, int favoriteCount) {
        if (this.morphTabButton == null) {
            return;
        }
        this.morphTabButton.setSelected(this.tab == MorphTab.MORPH);
        this.bestiaryTabButton.setSelected(this.tab == MorphTab.BESTIARY);

        this.animalButton.setSelected(this.side == SideTab.ANIMAL).setSuffix(String.valueOf(animalCount));
        this.monsterButton.setSelected(this.side == SideTab.MONSTER).setSuffix(String.valueOf(monsterCount));
        this.bossButton.setSelected(this.side == SideTab.BOSS).setSuffix(String.valueOf(bossCount));
        this.favoriteButton.setSelected(this.side == SideTab.FAVORITES).setSuffix(String.valueOf(favoriteCount));
        this.favoriteButton.visible = this.tab == MorphTab.MORPH;
        if (!this.favoriteButton.visible && this.side == SideTab.FAVORITES) {
            this.side = SideTab.ANIMAL;
            this.animalButton.setSelected(true);
            this.favoriteButton.setSelected(false);
        }
    }

    /**
     * 进入某个生物的变体选择子界面。
     * <p>
     * 只有该实体类型确实存在多个形变定义时才进入；记录进入前的滚动位置，
     * 返回时恢复，子界面里的计数沿用主列表统计，不重复累加。
     *
     * @param type 要选择变体的实体类型
     */
    private void enterVariantSelection(EntityType<?> type) {
        List<Map.Entry<ResourceLocation, MorphDefinition>> defs = this.defsByEntity.get(type);
        if (defs == null || defs.size() <= 1) {
            return;
        }
        this.variantOf = type;
        this.variantReturnScroll = this.scrollRow;
        this.scrollRow = 0;
        this.backButton.visible = true;
        this.stateSignature = this.computeStateSignature();
        this.rebuildEntries();
        this.playClickSound(1.0F);
    }

    /**
     * 退出变体选择子界面，回到之前的主列表位置。
     */
    private void exitVariantSelection() {
        if (this.variantOf == null) {
            return;
        }
        this.variantOf = null;
        this.scrollRow = this.variantReturnScroll;
        if (this.backButton != null) {
            this.backButton.visible = false;
        }
        this.stateSignature = this.computeStateSignature();
        this.rebuildEntries();
    }

    /**
     * 切换顶部页签。
     * <p>
     * 切到图鉴页时若停留在收藏分类则回退到生物，并重置滚动位置。
     *
     * @param newTab 目标页签
     */
    private void switchTab(MorphTab newTab) {
        this.exitVariantSelection();
        if (this.tab == newTab) {
            return;
        }
        this.tab = newTab;
        if (newTab == MorphTab.BESTIARY && this.side == SideTab.FAVORITES) {
            this.side = SideTab.ANIMAL;
        }
        this.scrollRow = 0;
        this.stateSignature = this.computeStateSignature();
        this.rebuildEntries();
        this.rememberState();
    }

    /**
     * 切换左侧分类。
     * <p>
     * 收藏分类只在形变页可用，切换后重置滚动位置并重建条目。
     *
     * @param newSide 目标分类
     */
    private void switchSide(SideTab newSide) {
        this.exitVariantSelection();
        if (this.side == newSide || (newSide == SideTab.FAVORITES && this.tab != MorphTab.MORPH)) {
            return;
        }
        this.side = newSide;
        this.scrollRow = 0;
        this.stateSignature = this.computeStateSignature();
        this.rebuildEntries();
        this.rememberState();
    }

    /**
     * 计算卡片列表占用的总行数。
     *
     * @return 向上取整后的行数
     */
    private int totalRows() {
        return (this.entries.size() + COLS - 1) / COLS;
    }

    /**
     * 计算最大可滚动行数。
     *
     * @return 总行数超过可见行数时它们的差值，否则为 0
     */
    private int maxScrollRow() {
        return Math.max(0, this.totalRows() - VISIBLE_ROWS);
    }

    /**
     * 计算相邻两行卡片之间的步进距离。
     *
     * @return 卡片高度加卡片间距
     */
    private int cardRowStep() {
        return GuiTextures.CARD_H + GuiTextures.CARD_GAP;
    }

    /**
     * 渲染整个界面。
     * <p>
     * 依次绘制背景、面板底板、卡片网格、滚动条、空列表提示与控件，
     * 最后为鼠标悬停的卡片渲染提示框。
     *
     * @param graphics    绘图上下文
     * @param mouseX      鼠标横坐标
     * @param mouseY      鼠标纵坐标
     * @param partialTick 帧间时间比例
     */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.refreshIfChanged();

        this.renderBackground(graphics, mouseX, mouseY, partialTick);

        // 主面板底板
        graphics.blit(GuiTextures.PANEL, this.panelLeft, this.panelTop, 0.0F, 0.0F,
                GuiTextures.PANEL_W, GuiTextures.PANEL_H, GuiTextures.PANEL_W, GuiTextures.PANEL_H);

        // 卡片网格与滚动条
        int hoveredIndex = this.renderCards(graphics, mouseX, mouseY, partialTick);
        this.renderScrollbar(graphics);

        // 空列表提示
        if (this.entries.isEmpty()) {
            Component empty = this.emptyText();
            int centerX = this.panelLeft + GRID_X + (COLS * (GuiTextures.CARD_W + GuiTextures.CARD_GAP) - GuiTextures.CARD_GAP) / 2;
            int centerY = this.panelTop + GRID_Y + GRID_H / 2;
            graphics.drawCenteredString(this.font, empty, centerX, centerY - 4, 0xFF6E7C96);
        }

        // 顶部页签、侧栏按钮与关闭按钮
        for (Renderable renderable : this.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }

        if (hoveredIndex >= 0) {
            List<Component> tooltip = this.buildTooltip(this.entries.get(hoveredIndex));
            graphics.renderComponentTooltip(this.font, tooltip, mouseX, mouseY);
        }
    }

    /**
     * 根据当前页签与分类返回空列表提示文本。
     *
     * @return 对应的本地化提示组件
     */
    private Component emptyText() {
        if (this.tab == MorphTab.MORPH) {
            if (this.side == SideTab.FAVORITES) {
                return Component.translatable("transformation.gui.empty_favorites");
            }
            return Component.translatable("transformation.gui.empty_morph");
        }
        return Component.translatable("transformation.gui.empty_bestiary");
    }

    /**
     * 渲染当前可见的卡片。
     *
     * @param graphics    绘图上下文
     * @param mouseX      鼠标横坐标
     * @param mouseY      鼠标纵坐标
     * @param partialTick 帧间时间比例
     * @return 鼠标悬停的条目下标，没有悬停卡片时为 -1
     */
    private int renderCards(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int gridLeft = this.panelLeft + GRID_X;
        int gridTop = this.panelTop + GRID_Y;
        int step = this.cardRowStep();
        int hoveredIndex = -1;

        for (int i = 0; i < this.entries.size(); i++) {
            int row = i / COLS;
            if (row < this.scrollRow || row >= this.scrollRow + VISIBLE_ROWS) {
                continue;
            }
            int col = i % COLS;
            int x = gridLeft + col * (GuiTextures.CARD_W + GuiTextures.CARD_GAP);
            int y = gridTop + (row - this.scrollRow) * step;
            boolean hovered = mouseX >= x && mouseX < x + GuiTextures.CARD_W
                    && mouseY >= y && mouseY < y + GuiTextures.CARD_H;
            this.drawCard(graphics, this.entries.get(i), x, y, hovered, mouseX, mouseY);
            if (hovered) {
                hoveredIndex = i;
            }
        }
        return hoveredIndex;
    }

    /**
     * 绘制单张卡片。
     * <p>
     * 按锁定、当前形态、悬停等状态选择底图，再绘制模型预览、名字、血量，
     * 未解锁时盖遮罩并只显示问号，已收藏时在右上角画星标。
     *
     * @param graphics 绘图上下文
     * @param entry    卡片数据
     * @param x        卡片左上角横坐标
     * @param y        卡片左上角纵坐标
     * @param hovered  鼠标是否悬停在该卡片上
     * @param mouseX   鼠标横坐标，用于预览朝向
     * @param mouseY   鼠标纵坐标，用于预览朝向
     */
    private void drawCard(GuiGraphics graphics, CardEntry entry, int x, int y, boolean hovered, int mouseX, int mouseY) {
        boolean unlocked = entry.unlocked();

        // 卡片底图，按状态选贴图
        ResourceLocation cardTexture;
        if (!unlocked) {
            cardTexture = hovered ? GuiTextures.CARD_LOCKED_HOVER : GuiTextures.CARD_LOCKED;
        } else if (entry.current()) {
            cardTexture = GuiTextures.CARD_SELECTED;
        } else if (hovered) {
            cardTexture = GuiTextures.CARD_HOVER;
        } else {
            cardTexture = GuiTextures.CARD_NORMAL;
        }
        graphics.blit(cardTexture, x, y, 0.0F, 0.0F, GuiTextures.CARD_W, GuiTextures.CARD_H,
                GuiTextures.CARD_W, GuiTextures.CARD_H);

        // 生物模型预览，朝向跟随鼠标视角转动
        if (entry.preview() != null) {
            EntityPreviewRenderer.renderInBox(graphics, entry.preview(),
                    x + 2, y + CARD_PREVIEW_TOP, x + GuiTextures.CARD_W - 2, y + CARD_PREVIEW_BOTTOM, mouseX, mouseY);
        }

        if (!unlocked) {
            // 未收录时盖一层半透明遮罩，只露出剪影
            graphics.blit(GuiTextures.CARD_LOCKED_OVERLAY, x, y, 0.0F, 0.0F, GuiTextures.CARD_W, GuiTextures.CARD_H,
                    GuiTextures.CARD_W, GuiTextures.CARD_H);
            graphics.drawCenteredString(this.font, "???", x + GuiTextures.CARD_W / 2, y + CARD_NAME_Y, 0xFF5E6B82);
            return;
        }

        // 名字太宽时等比缩小，保证一行放得下
        String nameText = entry.name().getString();
        int nameColor = 0xFFE6ECF5;
        if (entry.name().getStyle().getColor() != null) {
            nameColor = 0xFF000000 | entry.name().getStyle().getColor().getValue();
        }
        int textWidth = this.font.width(nameText);
        float nameScale = Math.min(1.0F, 34.0F / Math.max(textWidth, 1));
        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        poseStack.translate(x + GuiTextures.CARD_W / 2.0D, y + CARD_NAME_Y, 0.0D);
        poseStack.scale(nameScale, nameScale, 1.0F);
        graphics.drawCenteredString(this.font, nameText, 0, 0, nameColor);
        poseStack.popPose();

        // 血量，心形贴图加数值
        if (entry.preview() != null) {
            String healthText = String.valueOf(Math.max(1, Mth.ceil(entry.preview().getMaxHealth())));
            int healthWidth = this.font.width(healthText);
            int totalWidth = GuiTextures.ICON_HEART_SIZE + 1 + healthWidth;
            int startX = x + (GuiTextures.CARD_W - totalWidth) / 2;
            graphics.blit(GuiTextures.ICON_HEART, startX, y + CARD_HEART_Y, 0.0F, 0.0F,
                    GuiTextures.ICON_HEART_SIZE, GuiTextures.ICON_HEART_SIZE,
                    GuiTextures.ICON_HEART_SIZE, GuiTextures.ICON_HEART_SIZE);
            graphics.drawString(this.font, healthText, startX + GuiTextures.ICON_HEART_SIZE + 1, y + CARD_HEART_Y + 1,
                    0xFFF2C7C7, false);
        }

        // 收藏星标，画在右上角
        if (entry.favorite()) {
            graphics.blit(GuiTextures.ICON_STAR, x + GuiTextures.CARD_W - GuiTextures.ICON_STAR_SIZE - 2, y + 2,
                    0.0F, 0.0F, GuiTextures.ICON_STAR_SIZE, GuiTextures.ICON_STAR_SIZE,
                    GuiTextures.ICON_STAR_SIZE, GuiTextures.ICON_STAR_SIZE);
        }
    }

    /**
     * 绘制滚动条轨道与滑块。
     * <p>
     * 没有可滚动内容时直接返回。
     *
     * @param graphics 绘图上下文
     */
    private void renderScrollbar(GuiGraphics graphics) {
        int maxRow = this.maxScrollRow();
        if (maxRow <= 0) {
            return;
        }
        int trackX = this.scrollTrackX();
        int trackY = this.scrollTrackY();
        int trackH = GuiTextures.SCROLL_TRACK_H;
        graphics.blit(GuiTextures.SCROLL_TRACK, trackX, trackY, 0.0F, 0.0F,
                GuiTextures.SCROLL_TRACK_W, trackH, GuiTextures.SCROLL_TRACK_W, trackH);

        this.drawThumb(graphics, trackX, this.scrollThumbY(), this.scrollThumbHeight());
    }

    /**
     * 获取滚动条轨道的屏幕横坐标。
     *
     * @return 轨道横坐标
     */
    private int scrollTrackX() {
        return this.panelLeft + SCROLL_X;
    }

    /**
     * 获取滚动条轨道的屏幕纵坐标。
     *
     * @return 轨道纵坐标
     */
    private int scrollTrackY() {
        return this.panelTop + SCROLL_Y;
    }

    /**
     * 计算滑块高度。
     * <p>
     * 按可见行数占总行数的比例计算，下限为一整块滑块贴图的高度。
     *
     * @return 滑块高度，单位像素
     */
    private int scrollThumbHeight() {
        int trackH = GuiTextures.SCROLL_TRACK_H;
        return Math.max(GuiTextures.SCROLL_THUMB_H, trackH * VISIBLE_ROWS / Math.max(1, this.totalRows()));
    }

    /**
     * 计算滑块的屏幕纵坐标。
     *
     * @return 滑块顶部纵坐标
     */
    private int scrollThumbY() {
        int trackH = GuiTextures.SCROLL_TRACK_H;
        int thumbH = this.scrollThumbHeight();
        return this.scrollTrackY() + (trackH - thumbH) * this.scrollRow / Math.max(1, this.maxScrollRow());
    }

    /**
     * 判断鼠标是否落在滚动条上。
     * <p>
     * 轨道只有 4 像素宽，命中区左右各放宽 4 像素方便按住拖动。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     * @return 落在命中区内且存在可滚动内容时返回 true
     */
    private boolean isOverScrollbar(double mouseX, double mouseY) {
        if (this.maxScrollRow() <= 0) {
            return false;
        }
        int x = this.scrollTrackX();
        int y = this.scrollTrackY();
        return mouseX >= x - 4 && mouseX <= x + GuiTextures.SCROLL_TRACK_W + 4
                && mouseY >= y && mouseY <= y + GuiTextures.SCROLL_TRACK_H;
    }

    /**
     * 拖动滚动条，让滑块中心跟随鼠标纵坐标并换算成对应的行。
     *
     * @param mouseY 鼠标纵坐标
     */
    private void scrollToMouse(double mouseY) {
        int maxRow = this.maxScrollRow();
        int trackH = GuiTextures.SCROLL_TRACK_H;
        int thumbH = this.scrollThumbHeight();
        int travel = trackH - thumbH;
        if (maxRow <= 0 || travel <= 0) {
            this.scrollRow = 0;
            return;
        }
        double thumbTop = mouseY - this.scrollTrackY() - thumbH / 2.0D;
        double ratio = Mth.clamp(thumbTop / travel, 0.0D, 1.0D);
        this.scrollRow = (int) Math.round(ratio * maxRow);
        this.rememberState();
    }

    /**
     * 鼠标拖动时处理滚动条拖拽。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     * @param button 鼠标按键，0 为左键
     * @param dragX  横向拖动距离
     * @param dragY  纵向拖动距离
     * @return 已处理拖动返回 true，否则交给父类处理
     */
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingScrollbar && button == 0) {
            this.scrollToMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    /**
     * 鼠标松开时结束滚动条拖拽。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     * @param button 鼠标按键，0 为左键
     * @return 已处理松开事件返回 true，否则交给父类处理
     */
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.draggingScrollbar && button == 0) {
            this.draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /**
     * 画滚动条滑块。
     * <p>
     * 贴图原生尺寸为 4x24，滑块更长时把中段纵向拉伸，上下各 6 像素圆角保持原样。
     * 若直接按目标高度整段采样会超出贴图高度导致纵向重复平铺，看起来像好几个滑块叠在一起。
     *
     * @param graphics 绘图上下文
     * @param x        滑块左上角横坐标
     * @param y        滑块左上角纵坐标
     * @param height   滑块目标高度
     */
    private void drawThumb(GuiGraphics graphics, int x, int y, int height) {
        int texW = GuiTextures.SCROLL_TRACK_W;
        int texH = GuiTextures.SCROLL_THUMB_H;
        int cap = Math.min(6, height / 2);
        int bottomCap = Math.min(cap, height - cap);
        int middle = height - cap - bottomCap;

        graphics.blit(GuiTextures.SCROLL_THUMB, x, y, texW, cap, 0.0F, 0.0F, texW, cap, texW, texH);
        int uvMidHeight = texH - cap - bottomCap;
        if (middle > 0 && uvMidHeight > 0) {
            graphics.blit(GuiTextures.SCROLL_THUMB, x, y + cap, texW, middle, 0.0F, cap, texW, uvMidHeight, texW, texH);
        }
        graphics.blit(GuiTextures.SCROLL_THUMB, x, y + cap + middle, texW, bottomCap, 0.0F, texH - bottomCap, texW, bottomCap, texW, texH);
    }

    /**
     * 解析主动技能的展示说明。
     * <p>
     * 优先使用形变定义里 ability.description 写的本地化键或文本；
     * 没写时按技能 id 查内置语言键 transformation.ability.desc.<id>，
     * 仍找不到时退回技能 id 本身；没有 ability 字段时返回 null，
     * 因为只打 has_ability 标签的情况已经有非 Shift 提示行了，不必再写一句空话。
     *
     * @param definition 形变定义
     * @param type       形变对应的实体类型，可为 null
     * @return 主动技能说明组件，没有具体说明时返回 null
     */
    private @Nullable Component abilityDescription(MorphDefinition definition, @Nullable EntityType<?> type) {
        Optional<AbilitySpec> spec = definition.ability();
        if (spec.isPresent()) {
            if (spec.get().description().isPresent()) {
                return describeText(spec.get().description().get());
            }
            String key = "transformation.ability.desc." + spec.get().id();
            if (I18n.exists(key)) {
                return Component.translatable(key);
            }
            return Component.literal(spec.get().id());
        }
        return null;
    }

    /**
     * 把 JSON 里写的说明文本解析成展示组件。
     * <p>
     * 文本是当前语言里存在的本地化键时按翻译显示，否则按普通文本原样显示，
     * 方便数据包作者既可以用语言文件提供多语言说明，也可以直接写文字。
     *
     * @param raw 原始文本或本地化键
     * @return 展示组件
     */
    private static Component describeText(String raw) {
        if (I18n.exists(raw)) {
            return Component.translatable(raw);
        }
        return Component.literal(raw);
    }

    /**
     * 把一条说明拆成多个条目，便于逐行展示。
     * <p>
     * 中文分号、英文分号、顿号、竖线和换行都视为分隔符，单个说明保持原样。
     * 语言键先取当前语言的译文再拆，因此数据包作者只要用分号写多段说明即可自动分行。
     *
     * @param text 已经解析好的说明组件
     * @return 拆分后的条目列表，至少一条
     */
    private static List<Component> describeEntries(Component text) {
        String value = text.getString();
        List<Component> entries = new ArrayList<>();
        for (String part : value.split("[；;、|\\n]+")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                entries.add(Component.literal(trimmed));
            }
        }
        if (entries.isEmpty()) {
            entries.add(Component.literal(value));
        }
        return entries;
    }

    /**
     * 向提示框追加一组说明。只有一条时沿用「标题：内容」单行格式，
     * 多条时改成标题单独一行、每条内容前面加「- 」各占一行。
     */
    private static void appendDetailGroup(List<Component> lines, String inlineKey, String headerKey,
                                          List<Component> entries, ChatFormatting color) {
        if (entries.isEmpty()) {
            return;
        }
        if (entries.size() == 1) {
            lines.add(Component.translatable(inlineKey, entries.get(0)).withStyle(color));
            return;
        }
        lines.add(Component.translatable(headerKey).withStyle(color));
        for (Component entry : entries) {
            lines.add(Component.literal("- ").append(entry).withStyle(color));
        }
    }

    /**
     * 构造卡片悬停提示框的文本行。
     * <p>
     * 依次显示名字、血量、击杀计数、技能与被动提示、解锁状态、代价和操作提示；
     * 击杀计数超过 10000 时折叠显示 10000+，按住 Shift 显示精确值并展开主动技能与被动说明；
     * 无定义或未解锁时提前返回，代价按玩家是否付得起用不同颜色显示。
     *
     * @param entry 悬停的卡片条目
     * @return 提示框的文本行列表
     */
    private List<Component> buildTooltip(CardEntry entry) {
        List<Component> lines = new ArrayList<>();
        Component nameLine = entry.name().copy();
        if (nameLine.getStyle().getColor() == null) {
            nameLine = nameLine.copy().withStyle(ChatFormatting.WHITE);
        }
        lines.add(nameLine.copy().withStyle(ChatFormatting.BOLD));

        if (entry.preview() != null) {
            lines.add(Component.translatable("transformation.tooltip.health",
                    Math.max(1, Mth.ceil(entry.preview().getMaxHealth()))).withStyle(ChatFormatting.GRAY));
        }

        MorphDefinition definition = entry.definition();
        if (definition == null) {
            lines.add(Component.translatable("transformation.tooltip.no_definition").withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        boolean shiftDown = Screen.hasShiftDown();
        Player viewer = this.minecraft.player;
        if (viewer != null) {
            int kills = MorphApi.killCount(viewer, entry.morphId());
            boolean capped = kills > 10000 && !shiftDown;
            String countText = capped ? "10000+" : String.valueOf(kills);
            lines.add(Component.translatable("transformation.tooltip.kills",
                    Component.literal(countText).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY));
            if (capped) {
                lines.add(Component.translatable("transformation.tooltip.kills_shift").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        EntityType<?> type = definition.entityType();
        // 变体是数据结构本身决定的：同一实体在主列表有多份定义时，点卡会先进入变体选择界面。
        // 变体子界面里每张卡就是具体形态，不再重复提示"拥有变体"。
        boolean hasVariants = this.variantOf == null && type != null
                && this.defsByEntity.getOrDefault(type, List.of()).size() > 1;
        // 技能提示同时认 JSON 的 ability 与 has_ability 标签，新增形变只加标签也能显示
        boolean hasAbility = MorphAbilities.has(definition) || MorphTraits.hasAbilityHint(type);
        boolean hasExtraAction = MorphTraits.hasExtraActionHint(type);
        List<String> passiveEntries = new ArrayList<>();
        if (type != null) {
            for (String key : MorphTraits.passiveKeys(type)) {
                if (!passiveEntries.contains(key)) {
                    passiveEntries.add(key);
                }
            }
        }
        for (String passive : definition.passive()) {
            if (!passiveEntries.contains(passive)) {
                passiveEntries.add(passive);
            }
        }
        if (shiftDown) {
            // 按住 Shift 展开主动技能与被动说明，文本来自 JSON 的本地化键或自动推导的实际特性
            if (hasAbility) {
                Component ability = this.abilityDescription(definition, type);
                if (ability != null) {
                    appendDetailGroup(lines, "transformation.tooltip.ability_detail",
                            "transformation.tooltip.ability_header",
                            describeEntries(ability), ChatFormatting.GOLD);
                }
            }
            List<Component> passiveDescriptions = new ArrayList<>();
            for (String passive : passiveEntries) {
                passiveDescriptions.addAll(describeEntries(describeText(passive)));
            }
            appendDetailGroup(lines, "transformation.tooltip.passive_detail",
                    "transformation.tooltip.passive_header", passiveDescriptions, ChatFormatting.LIGHT_PURPLE);
            if (hasExtraAction && type != null) {
                String actionKey = "transformation.extra_action." + BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
                if (I18n.exists(actionKey)) {
                    appendDetailGroup(lines, "transformation.tooltip.extra_action_detail",
                            "transformation.tooltip.extra_action_header",
                            describeEntries(Component.translatable(actionKey)), ChatFormatting.YELLOW);
                }
            }
            if (hasVariants) {
                // 列出该实体全部形变的名字，基础形态在前、变体按 id 升序，与变体子界面顺序一致
                List<Component> variants = new ArrayList<>();
                for (Map.Entry<ResourceLocation, MorphDefinition> def : this.defsByEntity.get(type)) {
                    variants.add(def.getValue().displayName(type));
                }
                appendDetailGroup(lines, "transformation.tooltip.variant_detail",
                        "transformation.tooltip.variant_header", variants, ChatFormatting.AQUA);
            }
        } else {
            if (hasAbility) {
                lines.add(Component.translatable("transformation.tooltip.ability").withStyle(ChatFormatting.AQUA));
            }
            if (!passiveEntries.isEmpty()) {
                lines.add(Component.translatable("transformation.tooltip.passive_hint").withStyle(ChatFormatting.AQUA));
            }
            if (hasExtraAction) {
                lines.add(Component.translatable("transformation.tooltip.extra_action").withStyle(ChatFormatting.AQUA));
            }
            if (hasVariants) {
                lines.add(Component.translatable("transformation.tooltip.variant_hint").withStyle(ChatFormatting.AQUA));
            }
        }
        boolean showDetailHint = !shiftDown
                && (hasAbility || !passiveEntries.isEmpty() || hasExtraAction || hasVariants);
        if (!entry.unlocked()) {
            lines.add(Component.translatable("transformation.tooltip.locked").withStyle(ChatFormatting.DARK_GRAY));
            if (showDetailHint) {
                lines.add(Component.translatable("transformation.tooltip.detail_hint").withStyle(ChatFormatting.DARK_GRAY));
            }
            return lines;
        }

        if (entry.current()) {
            lines.add(Component.translatable("transformation.tooltip.current").withStyle(ChatFormatting.GOLD));
        } else if (entry.collected()) {
            lines.add(Component.translatable("transformation.tooltip.unlocked").withStyle(ChatFormatting.GREEN));
        } else {
            lines.add(Component.translatable("transformation.tooltip.creative_direct").withStyle(ChatFormatting.AQUA));
        }

        List<MorphCost> costs = definition.costs();
        if (costs.isEmpty() || viewer == null || !MorphApi.costsApplyTo(viewer)) {
            lines.add(Component.translatable("transformation.tooltip.free").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("transformation.tooltip.cost_header").withStyle(ChatFormatting.GRAY));
            for (MorphCost cost : costs) {
                boolean affordable = cost.canAfford(viewer);
                lines.add(Component.literal(" ").append(cost.describe())
                        .withStyle(affordable ? ChatFormatting.WHITE : ChatFormatting.RED));
            }
        }

        if (hasVariants) {
            // 主列表里带变体的卡点击后进变体选择，不是直接形变
            lines.add(Component.translatable("transformation.tooltip.hint_variants").withStyle(ChatFormatting.DARK_GRAY));
        } else if (entry.current()) {
            lines.add(Component.translatable("transformation.tooltip.hint_cancel").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            lines.add(Component.translatable("transformation.tooltip.hint_morph").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (entry.collected()) {
            // 只有已收录的形变才能收藏或取消收藏
            lines.add(Component.translatable(entry.favorite()
                    ? "transformation.tooltip.hint_unfavorite"
                    : "transformation.tooltip.hint_favorite").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (showDetailHint) {
            lines.add(Component.translatable("transformation.tooltip.detail_hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    // 输入处理

    /**
     * 根据鼠标坐标找到对应的卡片条目。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     * @return 命中的卡片条目，落在网格外或卡片间隙里时返回 null
     */
    @Nullable
    private CardEntry cardAt(double mouseX, double mouseY) {
        int gridLeft = this.panelLeft + GRID_X;
        int gridTop = this.panelTop + GRID_Y;
        if (mouseX < gridLeft || mouseX >= gridLeft + COLS * (GuiTextures.CARD_W + GuiTextures.CARD_GAP) - GuiTextures.CARD_GAP) {
            return null;
        }
        if (mouseY < gridTop || mouseY >= gridTop + GRID_H) {
            return null;
        }
        int col = (int) ((mouseX - gridLeft) / (GuiTextures.CARD_W + GuiTextures.CARD_GAP));
        int relRow = (int) ((mouseY - gridTop) / this.cardRowStep());
        int localX = (int) ((mouseX - gridLeft) - col * (GuiTextures.CARD_W + GuiTextures.CARD_GAP));
        int localY = (int) ((mouseY - gridTop) - relRow * this.cardRowStep());
        if (localX >= GuiTextures.CARD_W || localY >= GuiTextures.CARD_H) {
            return null;
        }
        int index = (this.scrollRow + relRow) * COLS + col;
        return index >= 0 && index < this.entries.size() ? this.entries.get(index) : null;
    }

    /**
     * 处理鼠标点击。
     * <p>
     * 左键按住滚动条先开始拖拽，否则左键对卡片发送形变请求、右键发送收藏请求，
     * 两者都只对已解锁且有定义的形变生效，右键还要求已收录。
     *
     * @param mouseX 鼠标横坐标
     * @param mouseY 鼠标纵坐标
     * @param button 鼠标按键，0 左键、1 右键
     * @return 事件已处理返回 true，否则返回 false 或交给父类
     */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        // 左键点击或按住滚动条，开始拖拽并立刻跳到鼠标位置
        if (button == 0 && this.isOverScrollbar(mouseX, mouseY)) {
            this.draggingScrollbar = true;
            this.scrollToMouse(mouseY);
            return true;
        }
        CardEntry entry = this.cardAt(mouseX, mouseY);
        if (entry == null || !entry.unlocked() || entry.definition() == null) {
            return false;
        }
        if (button == 0) {
            // 主列表里点带变体的生物卡先进入变体选择，子界面里再点才是真正形变
            if (this.variantOf == null) {
                List<Map.Entry<ResourceLocation, MorphDefinition>> defs = this.defsByEntity.get(entry.entityType());
                if (defs != null && defs.size() > 1) {
                    this.enterVariantSelection(entry.entityType());
                    return true;
                }
            }
            // 左键切换成该形变，当前形态则取消形变
            PacketDistributor.sendToServer(new C2STransformPayload(entry.morphId()));
            this.playClickSound(1.0F);
            return true;
        }
        if (button == 1) {
            // 右键收藏或取消收藏，只对已收录的形变开放，创造模式下未收录的图鉴生物不能收藏
            if (!entry.collected()) {
                return false;
            }
            PacketDistributor.sendToServer(new C2SFavoritePayload(entry.morphId()));
            this.playClickSound(1.2F);
            return true;
        }
        return false;
    }

    /**
     * 播放界面按钮点击音效。
     *
     * @param pitch 音效音调
     */
    private void playClickSound(float pitch) {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
        }
    }

    /**
     * 处理鼠标滚轮，按行滚动卡片列表。
     *
     * @param mouseX  鼠标横坐标
     * @param mouseY  鼠标纵坐标
     * @param scrollX 横向滚动量，未使用
     * @param scrollY 纵向滚动量，正负决定滚动方向
     * @return 滚动位置发生变化返回 true，否则返回 false
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0D) {
            return false;
        }
        int next = Mth.clamp(this.scrollRow - (int) Math.signum(scrollY), 0, this.maxScrollRow());
        if (next != this.scrollRow) {
            this.scrollRow = next;
            this.rememberState();
            return true;
        }
        return false;
    }

    /**
     * 处理键盘按键，按打开界面的快捷键关闭界面。
     *
     * @param keyCode   按键码
     * @param scanCode  扫描码
     * @param modifiers 修饰键状态
     * @return 已处理按键返回 true，否则交给父类处理
     */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (MorphKeys.OPEN_GUI.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        // 变体子界面里 Esc 先返回主列表，而不是直接关闭界面
        if (this.variantOf != null && keyCode == 256) {
            this.exitVariantSelection();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /**
     * 判断该界面是否为暂停界面。
     *
     * @return 恒为 false，打开界面时游戏继续运行
     */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
