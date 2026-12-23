package com.chinaex123.transformation;

import com.chinaex123.transformation.api.MorphDefinition;
import com.chinaex123.transformation.api.MorphRegistry;
import com.chinaex123.transformation.config.ModCommonConfig;
import com.chinaex123.transformation.data.MODBlockTagsProvider;
import com.chinaex123.transformation.data.MODEntityTagsProvider;
import com.chinaex123.transformation.event.MorphEvents;
import com.chinaex123.transformation.init.MorphAttachments;
import com.chinaex123.transformation.network.MorphNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import org.slf4j.Logger;

@Mod(Transformation.MODID)
public class Transformation {
    public static final String MODID = "transformation";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Transformation(IEventBus modEventBus, ModContainer modContainer) {
        MorphAttachments.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SERVER, ModCommonConfig.SPEC);
        modEventBus.addListener((DataPackRegistryEvent.NewRegistry event) ->
                event.dataPackRegistry(MorphRegistry.KEY, MorphDefinition.CODEC, MorphDefinition.CODEC));
        modEventBus.addListener(MorphNetwork::register);
        modEventBus.addListener((GatherDataEvent event) -> {
            event.createProvider((output, lookup) -> new MODEntityTagsProvider(output, lookup, event.getExistingFileHelper()));
            event.createProvider((output, lookup) -> new MODBlockTagsProvider(output, lookup, event.getExistingFileHelper()));
        });
        MorphEvents.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
