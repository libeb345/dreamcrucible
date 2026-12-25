package com.dreamcrucible.run;

import com.dreamcrucible.config.CrucibleConfig;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;

/**
 * Ten in-run relics. They exist for one night only: taken from an altar, gone when you wake.
 * Effects are either a passive potion pulse or a flag the event handlers check.
 *
 * <p>Names and lore live in the language files ({@code item.dreamcrucible.relic_<id>} and
 * {@code .lore}), not here, so the item is translated like everything else the player reads.
 */
public enum RelicType {
    EMBER_HEART("ember_heart", "dreamcrucible:item/relic_ember_heart"),
    SLAG_GLOVE("slag_glove", "dreamcrucible:item/relic_slag_glove"),
    QUARTZ_PRISM("quartz_prism", "dreamcrucible:item/relic_quartz_prism"),
    VOID_NEEDLE("void_needle", "dreamcrucible:item/relic_void_needle"),
    HONEY_DROP("honey_drop", "dreamcrucible:item/relic_honey_drop"),
    OLD_DOORPLATE("old_doorplate", "dreamcrucible:item/relic_old_doorplate"),
    THUNDER_BELL("thunder_bell", "dreamcrucible:item/relic_thunder_bell"),
    FOLD_BOOTS("fold_boots", "dreamcrucible:item/relic_fold_boots"),
    SILENCE_BLANKET("silence_blanket", "dreamcrucible:item/relic_silence_blanket"),
    MOON_CHARM("moon_charm", "dreamcrucible:item/relic_moon_charm");

    private final String id;
    private final String texture;

    RelicType(String id, String texture) {
        this.id = id;
        this.texture = texture;
    }

    public String id() {
        return id;
    }

    public String texture() {
        return texture;
    }

    public static List<RelicType> all() {
        return List.of(values());
    }

    /** Passive pulse, applied every second while the run lasts. */
    public void pulse(ServerPlayer player) {
        switch (this) {
            case VOID_NEEDLE -> {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,
                        CrucibleConfig.i(CrucibleConfig.VALUES.nightVisionTicks), 0, false, false));
                player.fallDistance = 0.0F;
            }
            case MOON_CHARM -> player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                    CrucibleConfig.i(CrucibleConfig.VALUES.resistanceTicks), 0, false, false));
            case FOLD_BOOTS -> applyModifier(player, Attributes.MOVEMENT_SPEED, "fold_boots",
                    CrucibleConfig.d(CrucibleConfig.VALUES.foldBootsSpeed), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            default -> {
            }
        }
    }

    public void unequip(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(ResourceLocation.fromNamespaceAndPath("dreamcrucible", "fold_boots"));
        }
    }

    private static void applyModifier(ServerPlayer player, Holder<Attribute> attribute, String name, double amount,
                                      AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath("dreamcrucible", name);
        if (instance.getModifier(key) == null) {
            instance.addTransientModifier(new AttributeModifier(key, amount, operation));
        }
    }
}
