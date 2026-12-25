package com.dreamcrucible;

import com.dreamcore.api.DreamCoreApi;
import com.dreamcrucible.config.CrucibleConfig;
import com.dreamcrucible.content.CrucibleData;
import com.dreamcrucible.registry.ModBlocks;
import com.dreamcrucible.registry.ModComponents;
import com.dreamcrucible.registry.ModItems;
import com.dreamcrucible.registry.ModSounds;
import com.dreamcrucible.run.RunSession;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The content half: memories, places, reactions, and the dream you can walk around in. */
@Mod(DreamCrucible.MODID)
public class DreamCrucible {
    public static final String MODID = "dreamcrucible";
    public static final Logger LOGGER = LoggerFactory.getLogger("DreamCrucible");

    public DreamCrucible(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, CrucibleConfig.SPEC);
        CrucibleData.load();
        ModBlocks.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModComponents.DATA_COMPONENTS.register(modBus);
        ModSounds.register(modBus);
        DreamCoreApi.registerRunLauncher(new RunSession.Launcher());

    }
}
