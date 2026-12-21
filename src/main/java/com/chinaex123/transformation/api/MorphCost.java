package com.chinaex123.transformation.api;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * 一次形变所消耗的代价。
 * <p>
 * 内置三种实现：XpLevels 消耗经验等级，XpPoints 消耗经验值点数，ItemCost 消耗物品。
 * 所有判定与扣除都只在服务端调用。
 */
public sealed interface MorphCost permits MorphCost.XpLevels, MorphCost.XpPoints, MorphCost.ItemCost {

    /**
     * 检查玩家当前是否付得起这条代价。
     * <p>
     * 只做判定，不改动玩家数据，实际扣除需要再调用 consume。
     *
     * @param player 服务端玩家
     * @return 付得起返回 true，否则返回 false
     */
    boolean canAfford(Player player);

    /**
     * 扣除这条代价。
     * <p>
     * 调用前应先确认 canAfford 通过，否则可能出现扣除不足的情况。
     *
     * @param player 服务端玩家
     */
    void consume(Player player);

    /**
     * 生成给玩家看的消耗描述。
     *
     * @return 已本地化的描述组件，如经验等级 x3 或腐肉 x2
     */
    Component describe();

    /**
     * 按经验等级扣除的代价。
     *
     * @param levels 需要扣除的经验等级，小于等于 0 时不产生消耗
     */
    record XpLevels(int levels) implements MorphCost {

        /**
         * 检查玩家的经验等级是否足够。
         *
         * @param player 服务端玩家
         * @return 等级足够或配置为 0 时返回 true，否则返回 false
         */
        @Override
        public boolean canAfford(Player player) {
            return this.levels <= 0 || player.experienceLevel >= this.levels;
        }

        /**
         * 扣除对应的经验等级。
         *
         * @param player 服务端玩家
         */
        @Override
        public void consume(Player player) {
            if (this.levels > 0) {
                player.giveExperienceLevels(-this.levels);
            }
        }

        /**
         * 生成本条代价的展示文本。
         *
         * @return 经验等级消耗描述
         */
        @Override
        public Component describe() {
            return Component.translatable("transformation.cost.xp_levels", this.levels);
        }
    }

    /**
     * 按经验值点数扣除的代价。
     *
     * @param points 需要扣除的经验值点数，小于等于 0 时不产生消耗
     */
    record XpPoints(int points) implements MorphCost {

        /**
         * 检查玩家的总经验值是否足够。
         *
         * @param player 服务端玩家
         * @return 经验值足够或配置为 0 时返回 true，否则返回 false
         */
        @Override
        public boolean canAfford(Player player) {
            return this.points <= 0 || MorphCost.totalExperience(player) >= this.points;
        }

        /**
         * 扣除对应的经验值点数。
         * <p>
         * 按「等级总经验 + 当前等级进度」计算剩余总经验，反推新的等级与进度后写回并让服务端同步，
         * 不依赖可能失准的 totalExperience 字段，也能正确跨等级扣减。
         *
         * @param player 服务端玩家
         */
        @Override
        public void consume(Player player) {
            if (this.points <= 0) {
                return;
            }
            long remaining = Math.max(0L, MorphCost.totalExperience(player) - this.points);
            int low = 0;
            int high = Math.max(0, player.experienceLevel);
            while (low < high) {
                int mid = (low + high + 1) >>> 1;
                if (MorphCost.totalXpForLevel(mid) <= remaining) {
                    low = mid;
                } else {
                    high = mid - 1;
                }
            }
            int newLevel = low;
            int needed = MorphCost.xpNeededForLevel(newLevel);
            long inLevel = Math.max(0L, remaining - MorphCost.totalXpForLevel(newLevel));
            float newProgress = needed <= 0 ? 0.0F : Math.min(0.99999994F, (float) inLevel / (float) needed);
            if (player instanceof ServerPlayer serverPlayer) {
                // 标记经验不同步，下一 tick 服务端把新的等级与进度发给客户端
                serverPlayer.setExperienceLevels(newLevel);
            }
            player.experienceLevel = newLevel;
            player.experienceProgress = newProgress;
            player.totalExperience = (int) Math.min(Integer.MAX_VALUE, remaining);
        }

        /**
         * 生成本条代价的展示文本。
         *
         * @return 经验值消耗描述
         */
        @Override
        public Component describe() {
            return Component.translatable("transformation.cost.xp_points", this.points);
        }
    }

    /**
     * 计算升级到指定等级所需的总经验值。
     * <p>
     * 与原版升级曲线一致：0~16 级每级递增 2，17~31 级每级递增 5，32 级以上每级递增 9。
     *
     * @param level 经验等级，小于等于 0 时为 0
     * @return 从 0 级升到该等级累计所需的总经验值
     */
    static long totalXpForLevel(int level) {
        if (level <= 0) {
            return 0L;
        }
        if (level <= 16) {
            return (long) level * level + 6L * level;
        }
        if (level <= 31) {
            return Math.round(2.5D * level * level - 40.5D * level + 360.0D);
        }
        return Math.round(4.5D * level * level - 162.5D * level + 2220.0D);
    }

    /**
     * 计算指定等级升到下一级所需经验值。
     *
     * @param level 当前经验等级
     * @return 升到下一级需要的经验值
     */
    static int xpNeededForLevel(int level) {
        if (level >= 30) {
            return 112 + (level - 30) * 9;
        }
        return level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
    }

    /**
     * 按等级与当前进度计算玩家当前总经验值。
     * <p>
     * 不直接读取 totalExperience 字段：/xp set levels、按等级扣费等操作不会维护该字段，
     * 会出现等级很高但字段偏低的情况；按等级曲线加当前进度计算的结果与经验条显示一致。
     *
     * @param player 玩家实例
     * @return 当前持有的总经验值
     */
    static long totalExperience(Player player) {
        int level = Math.max(0, player.experienceLevel);
        int needed = xpNeededForLevel(level);
        float progress = Mth.clamp(player.experienceProgress, 0.0F, 1.0F);
        long inLevel = Math.clamp(needed - 1L, 0L, Math.round((double) progress * (double) needed));
        return totalXpForLevel(level) + inLevel;
    }

    /**
     * 按物品扣除的代价。
     * <p>
     * 物品可以用 id、标签或原版 Ingredient 写法指定；判定时统计主背包 36 格，
     * 扣除时按 Inventory 中的格子顺序逐格扣除。
     *
     * @param ingredient 匹配物品的配方成分
     * @param count      需要消耗的物品数量，取值 1 到 99999
     */
    record ItemCost(Ingredient ingredient, int count) implements MorphCost {

        /**
         * 物品字段的简写字符串编解码器。
         * <p>
         * 支持直接写物品 id、标签（以 # 开头），或原版 Ingredient 写法，
         * 包括数组、item 对象与 tag 对象。
         */
        private static final Codec<Ingredient> ITEM_STRING = Codec.STRING.comapFlatMap(ItemCost::parseItemString, ItemCost::formatItemString);

        /** 编解码器：优先按原版 Ingredient 解析，失败后再尝试简写字符串。 */
        public static final Codec<Ingredient> INGREDIENT_CODEC = Codec.either(Ingredient.CODEC_NONEMPTY, ITEM_STRING)
                .xmap(either -> either.left().orElseGet(() -> either.right().orElseThrow()), Either::left);

        /** 物品代价的编解码器，count 缺省为 1 且限制在 1 到 99999 之间。 */
        public static final Codec<ItemCost> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                INGREDIENT_CODEC.fieldOf("item").forGetter(ItemCost::ingredient),
                Codec.intRange(1, 99999).optionalFieldOf("count", 1).forGetter(ItemCost::count)
        ).apply(instance, ItemCost::new));

        /**
         * 把简写字符串解析为物品配方成分。
         * <p>
         * # 开头视为物品标签，其余视为物品 id；id 非法或物品未注册时返回错误结果。
         *
         * @param raw 配置里的物品字符串
         * @return 解析出的配方成分或带原因的错误结果
         */
        private static DataResult<Ingredient> parseItemString(String raw) {
            if (raw.startsWith("#")) {
                ResourceLocation tagId = ResourceLocation.tryParse(raw.substring(1));
                if (tagId == null) {
                    return DataResult.error(() -> "Invalid item tag: " + raw);
                }
                return DataResult.success(Ingredient.of(TagKey.create(Registries.ITEM, tagId)));
            }
            ResourceLocation itemId = ResourceLocation.tryParse(raw);
            if (itemId == null) {
                return DataResult.error(() -> "Invalid item id: " + raw);
            }
            Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
            if (item == null) {
                return DataResult.error(() -> "Unknown item: " + raw);
            }
            return DataResult.success(Ingredient.of(item));
        }

        /**
         * 把配方成分反向序列化为简写字符串。
         * <p>
         * 只有恰好包含一个物品时才能写成 id，多物品或取不到 id 时返回空串。
         *
         * @param ingredient 待序列化的配方成分
         * @return 物品 id 字符串，无法简写时为空串
         */
        private static String formatItemString(Ingredient ingredient) {
            ItemStack[] stacks = ingredient.getItems();
            if (stacks.length != 1) {
                return "";
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stacks[0].getItem());
            return id.toString();
        }

        /**
         * 检查主背包里的物品数量是否足够。
         *
         * @param player 服务端玩家
         * @return 匹配数量达到 count 时返回 true，否则返回 false
         */
        @Override
        public boolean canAfford(Player player) {
            return this.countIn(player) >= this.count;
        }

        /**
         * 统计主背包 36 格里匹配该 Ingredient 的物品总数。
         *
         * @param player 服务端玩家
         * @return 匹配的物品数量总和
         */
        public int countIn(Player player) {
            int total = 0;
            for (ItemStack stack : player.getInventory().items) {
                if (!stack.isEmpty() && this.ingredient.test(stack)) {
                    total += stack.getCount();
                }
            }
            return total;
        }

        /**
         * 按格子顺序扣除物品，跨多格时逐格凑够数量。
         *
         * @param player 服务端玩家
         */
        @Override
        public void consume(Player player) {
            int remaining = this.count;
            for (ItemStack stack : player.getInventory().items) {
                if (remaining <= 0) {
                    break;
                }
                if (!stack.isEmpty() && this.ingredient.test(stack)) {
                    int taken = Math.min(remaining, stack.getCount());
                    stack.shrink(taken);
                    remaining -= taken;
                }
            }
        }

        /**
         * 取用于展示的代表物品名。
         *
         * @return 多物品 Ingredient 取第一个物品名，无可用物品时返回问号
         */
        public Component itemName() {
            ItemStack[] stacks = this.ingredient.getItems();
            return stacks.length > 0 ? stacks[0].getHoverName() : Component.literal("?");
        }

        /**
         * 生成本条代价的展示文本。
         *
         * @return 物品数量与名称组成的消耗描述
         */
        @Override
        public Component describe() {
            return Component.translatable("transformation.cost.item", this.count, this.itemName());
        }
    }
}
