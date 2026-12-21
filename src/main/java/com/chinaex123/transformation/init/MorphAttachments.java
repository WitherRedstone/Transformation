package com.chinaex123.transformation.init;

import com.chinaex123.transformation.Transformation;
import com.chinaex123.transformation.data.PlayerMorphData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public interface MorphAttachments {
    DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Transformation.MODID);

    Supplier<AttachmentType<PlayerMorphData>> PLAYER_MORPH = ATTACHMENT_TYPES.register("player_morph",
            () -> AttachmentType.builder(PlayerMorphData::new)
                    .serialize(PlayerMorphData.CODEC)
                    .copyOnDeath()
                    .sync(PlayerMorphData.STREAM_CODEC)
                    .build()
    );

    static void register(IEventBus modBus) {
        ATTACHMENT_TYPES.register(modBus);
    }
}
