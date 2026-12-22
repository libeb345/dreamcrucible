package com.dreamcrucible.registry;

import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.block.ActionBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Three interactable blocks and the creative tab that holds everything. */
public final class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DreamCrucible.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DreamCrucible.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DreamCrucible.MODID);

    public static final DeferredBlock<Block> WAKE_BELL = register("wake_bell", ActionBlock.Action.WAKE_BELL, 3.0F);
    public static final DeferredBlock<Block> DREAM_WELL = register("dream_well", ActionBlock.Action.DREAM_WELL, 4.0F);
    public static final DeferredBlock<Block> RELIC_ALTAR = register("relic_altar", ActionBlock.Action.RELIC_ALTAR, 3.5F);

    private ModBlocks() {
    }

    private static DeferredBlock<Block> register(String name, ActionBlock.Action action, float strength) {
        DeferredBlock<Block> block = BLOCKS.register(name, () -> new ActionBlock(action,
                BlockBehaviour.Properties.of().strength(strength).sound(SoundType.STONE).requiresCorrectToolForDrops()));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.dreamcrucible.main"))
                    .icon(() -> new ItemStack(WAKE_BELL.get()))
                    .displayItems((params, output) -> {
                        output.accept(WAKE_BELL.get());
                        output.accept(DREAM_WELL.get());
                        output.accept(RELIC_ALTAR.get());
                        for (DeferredItem<? extends Item> item : ModItems.RELICS.values()) {
                            output.accept(item.get());
                        }
                        com.dreamcrucible.content.Blueprints.all().stream().findFirst()
                                .ifPresent(blueprint -> output.accept(ModItems.blueprintScroll(blueprint)));
                    })
                    .build());
}
