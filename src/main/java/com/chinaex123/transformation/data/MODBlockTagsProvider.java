package com.chinaex123.transformation.data;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.init.MODBlockTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public final class MODBlockTagsProvider extends BlockTagsProvider {

    public MODBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                                ExistingFileHelper existingFileHelper) {
        super(output, lookup, Transformation.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(MODBlockTags.GOAT_HORN_BLOCKS).add(
                Blocks.STONE,
                Blocks.PACKED_ICE,
                Blocks.IRON_ORE,
                Blocks.COAL_ORE,
                Blocks.COPPER_ORE,
                Blocks.EMERALD_ORE,
                Blocks.OAK_LOG,
                Blocks.SPRUCE_LOG,
                Blocks.BIRCH_LOG,
                Blocks.JUNGLE_LOG,
                Blocks.ACACIA_LOG,
                Blocks.DARK_OAK_LOG,
                Blocks.MANGROVE_LOG,
                Blocks.CHERRY_LOG,
                Blocks.STRIPPED_OAK_LOG,
                Blocks.STRIPPED_SPRUCE_LOG,
                Blocks.STRIPPED_BIRCH_LOG,
                Blocks.STRIPPED_JUNGLE_LOG,
                Blocks.STRIPPED_ACACIA_LOG,
                Blocks.STRIPPED_DARK_OAK_LOG,
                Blocks.STRIPPED_MANGROVE_LOG,
                Blocks.STRIPPED_CHERRY_LOG
        );

        // 嗅探兽可嗅探的松软方块；苍白苔藓块在 1.21.1 尚不存在，用注册表解析兜底
        var sniff = tag(MODBlockTags.SNIFF_DIG_BLOCKS);
        sniff.add(
                Blocks.DIRT,
                Blocks.GRASS_BLOCK,
                Blocks.MYCELIUM,
                Blocks.COARSE_DIRT,
                Blocks.ROOTED_DIRT,
                Blocks.MOSS_BLOCK,
                Blocks.MUD,
                Blocks.MUDDY_MANGROVE_ROOTS
        );
        BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("minecraft:pale_moss_block"))
                .ifPresent(sniff::add);
    }
}
