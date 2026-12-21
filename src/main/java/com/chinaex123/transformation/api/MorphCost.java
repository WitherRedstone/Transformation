package com.chinaex123.transformation.api;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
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
            return this.points <= 0 || player.totalExperience >= this.points;
        }

        /**
         * 扣除对应的经验值点数。
         *
         * @param player 服务端玩家
         */
        @Override
        public void consume(Player player) {
            if (this.points > 0) {
                player.giveExperiencePoints(-this.points);
            }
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
