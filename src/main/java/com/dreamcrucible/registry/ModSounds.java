package com.dreamcrucible.registry;

import com.dreamcrucible.DreamCrucible;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The sounds that make the content mod's verbs audible: ringing the bell, going down the well,
 * taking a relic, the boss rising, a blueprint forged. Each maps to a vanilla sound in
 * {@code assets/dreamcrucible/sounds.json}, with its own subtitle in both languages.
 */
public final class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, DreamCrucible.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> BELL = register("bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> WELL = register("well");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALTAR = register("altar");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOSS = register("boss");
    public static final DeferredHolder<SoundEvent, SoundEvent> FORGE = register("forge");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(DreamCrucible.MODID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
