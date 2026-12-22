package com.chinaex123.transformation.init;

import com.chinaex123.transformation.Transformation;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class MODBlockTags {

    /** 山羊冲撞时能把角撞掉的方块。 */
    public static final TagKey<Block> GOAT_HORN_BLOCKS = tag("goat_horn_blocks");

    /** 嗅探兽形变可嗅探挖掘出战利品的方块。 */
    public static final TagKey<Block> SNIFF_DIG_BLOCKS = tag("sniff_dig_blocks");

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Transformation.MODID, path));
    }
}
