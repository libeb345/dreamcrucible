package com.dreamcrucible.run;

import net.minecraft.network.chat.Component;

import java.util.Optional;

/**
 * One rule bent for a single night. A run draws exactly one trait from its seed, so two nights with
 * the same memories still ask for different decisions: the trait never adds stats, it changes what
 * the run allows or costs.
 */
public enum DreamTrait {

    /** Start with more lucidity than usual. */
    LUCID("lucid"),
    /** Every layer spawns one more monster. */
    ECHOING("echoing"),
    /** Every layer down adds one more erosion. */
    THIN("thin"),
    /** Ringing the wake bell always costs one lucidity. */
    DEAF_BELL("deaf_bell");

    private final String id;

    DreamTrait(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public Component displayName() {
        return Component.translatable("dreamcrucible.trait." + id);
    }

    public Component summary() {
        return Component.translatable("dreamcrucible.trait." + id + ".desc");
    }

    /** The same seed always draws the same trait; ascending seeds walk through the whole pool. */
    public static DreamTrait pick(long seed) {
        return values()[Math.floorMod(seed, values().length)];
    }

    public static Optional<DreamTrait> byId(String id) {
        for (DreamTrait trait : values()) {
            if (trait.id.equalsIgnoreCase(id)) {
                return Optional.of(trait);
            }
        }
        return Optional.empty();
    }

    public int lucidityBonus() {
        return this == LUCID ? 2 : 0;
    }

    public int extraMobsPerLayer() {
        return this == ECHOING ? 1 : 0;
    }

    public int extraErosionPerLayer() {
        return this == THIN ? 1 : 0;
    }

    public boolean bellAlwaysCosts() {
        return this == DEAF_BELL;
    }
}
