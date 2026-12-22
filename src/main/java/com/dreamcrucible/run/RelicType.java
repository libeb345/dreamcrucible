package com.dreamcrucible.run;

import com.dreamcrucible.config.CrucibleConfig;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Ten in-run relics. They exist for one night only: taken from an altar, gone when you wake.
 * Effects are either a passive potion pulse or a flag the event handlers check.
 */
public enum RelicType {
    EMBER_HEART("ember_heart", "余烬之心", "Ember Heart", "dreamcrucible:item/relic_ember_heart",
            "命中时点燃目标", "Hits set the target alight"),
    SLAG_GLOVE("slag_glove", "炉渣手套", "Slag Glove", "dreamcrucible:item/relic_slag_glove",
            "火焰伤害减半", "Fire damage is halved"),
    QUARTZ_PRISM("quartz_prism", "石英棱镜", "Quartz Prism", "dreamcrucible:item/relic_quartz_prism",
            "每层第一次受伤免疫", "The first hit each layer is ignored"),
    VOID_NEEDLE("void_needle", "虚空针", "Void Needle", "dreamcrucible:item/relic_void_needle",
            "夜视，且不受摔落伤害", "Night vision, and falling cannot hurt you"),
    HONEY_DROP("honey_drop", "蜜滴", "Honey Drop", "dreamcrucible:item/relic_honey_drop",
            "击杀回复 2 点生命", "Kills restore two hearts"),
    OLD_DOORPLATE("old_doorplate", "旧门牌", "Old Doorplate", "dreamcrucible:item/relic_old_doorplate",
            "低血量时被送回本层入口", "Below three hearts you are pulled back to the entrance"),
    THUNDER_BELL("thunder_bell", "鸣雷铃", "Thunder Bell", "dreamcrucible:item/relic_thunder_bell",
            "进入新一层时周围怪物被定住", "Entering a layer stuns nearby monsters"),
    FOLD_BOOTS("fold_boots", "折跃靴", "Fold Boots", "dreamcrucible:item/relic_fold_boots",
            "移动速度提升", "You move faster"),
    SILENCE_BLANKET("silence_blanket", "静默毯", "Silence Blanket", "dreamcrucible:item/relic_silence_blanket",
            "怪物不会主动锁定你", "Monsters do not pick you as a target"),
    MOON_CHARM("moon_charm", "月露护符", "Moon Charm", "dreamcrucible:item/relic_moon_charm",
            "持续抗性提升", "Constant resistance");

    private final String id;
    private final String zh;
    private final String en;
    private final String texture;
    private final String zhLore;
    private final String enLore;

    RelicType(String id, String zh, String en, String texture, String zhLore, String enLore) {
        this.id = id;
        this.zh = zh;
        this.en = en;
        this.texture = texture;
        this.zhLore = zhLore;
        this.enLore = enLore;
    }

    public String id() {
        return id;
    }

    public String zh() {
        return zh;
    }

    public String en() {
        return en;
    }

    public String texture() {
        return texture;
    }

    public String lore(boolean chinese) {
        return chinese ? zhLore : enLore;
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
