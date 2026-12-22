package com.dreamcrucible.registry;

import com.dreamcrucible.DreamCrucible;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The one custom component the content pack needs: which blueprint a scroll is. */
public final class ModComponents {

    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, DreamCrucible.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BLUEPRINT =
            DATA_COMPONENTS.register("blueprint", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                    .build());

    private ModComponents() {
    }
}
