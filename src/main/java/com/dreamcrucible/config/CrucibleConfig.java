package com.dreamcrucible.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Every number the content pack balances with: what counts as a day worth remembering, what a layer
 * of the dream costs, and how big the place you walk in is.
 *
 * <p>Nothing here is baked into a class: the capture layer, the run and the arena builder all read
 * these, so a pack author can retune the whole thing in {@code config/dreamcrucible-common.toml}.
 */
public final class CrucibleConfig {

    public static final ModConfigSpec SPEC;
    public static final Values VALUES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        VALUES = new Values(builder);
        SPEC = builder.build();
    }

    private CrucibleConfig() {
    }

    /** Reads a value, or its default while the file has not been loaded yet. */
    public static int i(ModConfigSpec.IntValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static double d(ModConfigSpec.DoubleValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static boolean b(ModConfigSpec.BooleanValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    /** Safe to read at any time: before the file is read, the defaults below are what a player gets. */
    public static final class Values {
        public final ModConfigSpec.IntValue logsForADay;
        public final ModConfigSpec.IntValue stoneForADay;
        public final ModConfigSpec.IntValue harvestForADay;
        public final ModConfigSpec.IntValue walkForADay;
        public final ModConfigSpec.DoubleValue walkSampleLimit;
        public final ModConfigSpec.DoubleValue cartForARide;
        public final ModConfigSpec.DoubleValue cartSampleLimit;
        public final ModConfigSpec.IntValue stillSeconds;
        public final ModConfigSpec.IntValue skySeconds;
        public final ModConfigSpec.IntValue fireSeconds;
        public final ModConfigSpec.IntValue rainSeconds;
        public final ModConfigSpec.IntValue lavaGraceTicks;
        public final ModConfigSpec.DoubleValue lostDistance;
        public final ModConfigSpec.DoubleValue idleWalkLimit;
        public final ModConfigSpec.DoubleValue creeperHomeRadius;
        public final ModConfigSpec.IntValue firstNightWindowTicks;
        public final ModConfigSpec.IntValue idleCheckStart;
        public final ModConfigSpec.IntValue idleCheckEnd;

        public final ModConfigSpec.IntValue maxLayers;
        public final ModConfigSpec.IntValue startingLucidity;
        public final ModConfigSpec.IntValue lucidityUnlockBonus;
        public final ModConfigSpec.IntValue erosionPerLayer;
        public final ModConfigSpec.IntValue erosionPerLayerWithMargin;
        public final ModConfigSpec.IntValue erosionMax;
        public final ModConfigSpec.IntValue bossLayer;
        public final ModConfigSpec.IntValue mobsBase;
        public final ModConfigSpec.IntValue mobsPerLayer;
        public final ModConfigSpec.DoubleValue mobHealthPerLayer;
        public final ModConfigSpec.DoubleValue mobDamagePerLayer;
        public final ModConfigSpec.DoubleValue bossHealth;
        public final ModConfigSpec.DoubleValue bossDamage;
        public final ModConfigSpec.DoubleValue bossSpeed;
        public final ModConfigSpec.IntValue bossErosionRelief;
        public final ModConfigSpec.IntValue residuePerLayer;
        public final ModConfigSpec.IntValue bossResidueBonus;
        public final ModConfigSpec.IntValue bellLucidityThreshold;
        public final ModConfigSpec.IntValue erosionNightmare;
        public final ModConfigSpec.BooleanValue traitsEnabled;

        public final ModConfigSpec.IntValue roomsPerSide;
        public final ModConfigSpec.IntValue roomSize;
        public final ModConfigSpec.IntValue roomHeight;
        public final ModConfigSpec.IntValue arenaSlots;
        public final ModConfigSpec.IntValue baseY;
        public final ModConfigSpec.IntValue rescueBelowY;

        public final ModConfigSpec.DoubleValue foldBootsSpeed;
        public final ModConfigSpec.IntValue nightVisionTicks;
        public final ModConfigSpec.IntValue resistanceTicks;
        public final ModConfigSpec.DoubleValue honeyHeal;
        public final ModConfigSpec.DoubleValue doorplateHealth;
        public final ModConfigSpec.IntValue doorplateCooldownTicks;
        public final ModConfigSpec.DoubleValue doorplateHeal;

        public final ModConfigSpec.BooleanValue skillsEnabled;
        public final ModConfigSpec.IntValue skillCooldownTicks;
        public final ModConfigSpec.IntValue foldStepCost;
        public final ModConfigSpec.IntValue foldStepDistance;
        public final ModConfigSpec.IntValue honeyMendCost;
        public final ModConfigSpec.DoubleValue honeyMendHeal;
        public final ModConfigSpec.IntValue silenceVeilCost;
        public final ModConfigSpec.IntValue silenceVeilSeconds;

        public final ModConfigSpec.IntValue leadsSearchRadiusChunks;
        public final ModConfigSpec.BooleanValue leadsSkipExistingChunks;

        Values(ModConfigSpec.Builder builder) {
            builder.push("capture");
            logsForADay = builder.comment("Logs to break in one day for the chopping memory.")
                    .defineInRange("logsForADay", 16, 1, 4096);
            stoneForADay = builder.comment("Stone to mine in one day for the quarrying memory.")
                    .defineInRange("stoneForADay", 64, 1, 65536);
            harvestForADay = builder.comment("Crops to pick up in one day for the harvest memory.")
                    .defineInRange("harvestForADay", 32, 1, 4096);
            walkForADay = builder.comment("Blocks to walk in one day for the long-walk memory.")
                    .defineInRange("walkForADay", 1000, 1, 1_000_000);
            walkSampleLimit = builder.comment("A step longer than this is a teleport, not walking.")
                    .defineInRange("walkSampleLimit", 8.0, 1.0, 256.0);
            cartForARide = builder.comment("Blocks ridden in a minecart for the minecart memory.")
                    .defineInRange("cartForARide", 200.0, 1.0, 100_000.0);
            cartSampleLimit = builder.comment("A jump longer than this is a teleport out of the cart.")
                    .defineInRange("cartSampleLimit", 4.0, 1.0, 256.0);
            stillSeconds = builder.comment("Seconds standing almost still for the standing-still memory.")
                    .defineInRange("stillSeconds", 120, 1, 7200);
            skySeconds = builder.comment("Seconds looking up for the sky-watching memory.")
                    .defineInRange("skySeconds", 60, 1, 7200);
            fireSeconds = builder.comment("Seconds next to a fire for the firelight memory.")
                    .defineInRange("fireSeconds", 45, 1, 7200);
            rainSeconds = builder.comment("Seconds standing in the rain for the rain memory.")
                    .defineInRange("rainSeconds", 20, 1, 7200);
            lavaGraceTicks = builder.comment("Ticks you may still be in lava before escaping counts.")
                    .defineInRange("lavaGraceTicks", 120, 1, 1200);
            lostDistance = builder.comment("Distance from world spawn at night that counts as lost.")
                    .defineInRange("lostDistance", 512.0, 16.0, 1_000_000.0);
            idleWalkLimit = builder.comment("Walking under this in a day still counts as an idle day.")
                    .defineInRange("idleWalkLimit", 200.0, 0.0, 100_000.0);
            creeperHomeRadius = builder.comment("How close to your respawn point a creeper must blow up.")
                    .defineInRange("creeperHomeRadius", 16.0, 1.0, 256.0);
            firstNightWindowTicks = builder.comment("Time of day (ticks after dawn) that still counts as the first night's end.")
                    .defineInRange("firstNightWindowTicks", 10, 0, 12000);
            idleCheckStart = builder.comment("Time of day the idle-day count is taken, in ticks (23400 = dusk).")
                    .defineInRange("idleCheckStart", 23400, 0, 23999);
            idleCheckEnd = builder.comment("Last tick the idle-day count may be taken.")
                    .defineInRange("idleCheckEnd", 23800, 1, 24000);
            builder.pop();

            builder.push("run");
            maxLayers = builder.comment("Deepest layer the well will take you to.")
                    .defineInRange("maxLayers", 5, 1, 64);
            startingLucidity = builder.comment("Lucidity you wake into a run with.")
                    .defineInRange("startingLucidity", 10, 0, 100);
            lucidityUnlockBonus = builder.comment("Extra lucidity from the deep_lucidity upgrade.")
                    .defineInRange("lucidityUnlockBonus", 2, 0, 100);
            erosionPerLayer = builder.comment("Erosion added each time you go a layer deeper.")
                    .defineInRange("erosionPerLayer", 12, 0, 1000);
            erosionPerLayerWithMargin = builder.comment("Erosion per layer with the dream_margin upgrade.")
                    .defineInRange("erosionPerLayerWithMargin", 6, 0, 1000);
            erosionMax = builder.comment("Erosion is clamped here; at 100 the bell goes mute.")
                    .defineInRange("erosionMax", 140, 0, 1000);
            bellLucidityThreshold = builder.comment("Erosion at which ringing the bell costs lucidity.")
                    .defineInRange("bellLucidityThreshold", 60, 0, 1000);
            erosionNightmare = builder.comment("Erosion at which the dream turns nightmare and the bell goes mute.")
                    .defineInRange("erosionNightmare", 100, 1, 1000);
            bossLayer = builder.comment("Layer the boss rises on.")
                    .defineInRange("bossLayer", 3, 1, 64);
            mobsBase = builder.comment("Mobs in the first layer.")
                    .defineInRange("mobsBase", 2, 0, 128);
            mobsPerLayer = builder.comment("Extra mobs per layer.")
                    .defineInRange("mobsPerLayer", 1, 0, 128);
            mobHealthPerLayer = builder.comment("Extra max health per layer, on top of the mob's own.")
                    .defineInRange("mobHealthPerLayer", 4.0, 0.0, 1024.0);
            mobDamagePerLayer = builder.comment("Extra attack damage per layer.")
                    .defineInRange("mobDamagePerLayer", 1.0, 0.0, 1024.0);
            bossHealth = builder.comment("Max health of the shadow wolf.")
                    .defineInRange("bossHealth", 90.0, 1.0, 4096.0);
            bossDamage = builder.comment("Attack damage of the shadow wolf.")
                    .defineInRange("bossDamage", 12.0, 0.0, 4096.0);
            bossSpeed = builder.comment("Movement speed of the shadow wolf.")
                    .defineInRange("bossSpeed", 0.42, 0.01, 4.0);
            bossErosionRelief = builder.comment("Erosion removed when the boss dies.")
                    .defineInRange("bossErosionRelief", 10, 0, 1000);
            residuePerLayer = builder.comment("Residue the run pays per layer reached.")
                    .defineInRange("residuePerLayer", 4, 0, 1000);
            bossResidueBonus = builder.comment("Extra residue for killing the boss.")
                    .defineInRange("bossResidueBonus", 6, 0, 1000);
            traitsEnabled = builder.comment("Whether each run draws a dream trait that bends one rule for the night.")
                    .define("traitsEnabled", true);
            builder.pop();

            builder.push("arena");
            roomsPerSide = builder.comment("Rooms per side; three makes a nine-room layer.")
                    .defineInRange("roomsPerSide", 3, 1, 16);
            roomSize = builder.comment("Side length of one room in blocks.")
                    .defineInRange("roomSize", 16, 5, 128);
            roomHeight = builder.comment("Inner height of one room in blocks.")
                    .defineInRange("roomHeight", 6, 3, 64);
            arenaSlots = builder.comment("How many players can dream at once before their rooms overlap.")
                    .defineInRange("arenaSlots", 1024, 16, 65536);
            baseY = builder.comment("Height the layer floor is built at.")
                    .defineInRange("baseY", 80, 0, 240);
            rescueBelowY = builder.comment("Falling below this height puts you back at the entrance.")
                    .defineInRange("rescueBelowY", 40, 0, 240);
            builder.pop();

            builder.push("relics");
            foldBootsSpeed = builder.comment("Movement bonus from the fold boots, as a fraction.")
                    .defineInRange("foldBootsSpeed", 0.2, 0.0, 10.0);
            nightVisionTicks = builder.comment("Night vision refresh from the void needle, in ticks.")
                    .defineInRange("nightVisionTicks", 260, 20, 24000);
            resistanceTicks = builder.comment("Resistance refresh from the moon charm, in ticks.")
                    .defineInRange("resistanceTicks", 60, 20, 24000);
            honeyHeal = builder.comment("Health restored per kill with the honey drop.")
                    .defineInRange("honeyHeal", 4.0, 0.0, 1024.0);
            doorplateHealth = builder.comment("Health at which the old doorplate pulls you back to the entrance.")
                    .defineInRange("doorplateHealth", 6.0, 0.0, 1024.0);
            doorplateCooldownTicks = builder
                    .comment("Ticks the old doorplate waits before it may rescue you again.")
                    .defineInRange("doorplateCooldownTicks", 200, 20, 7200);
            doorplateHeal = builder.comment("Health the old doorplate restores when it pulls you back.")
                    .defineInRange("doorplateHeal", 2.0, 0.0, 1024.0);
            builder.pop();

            builder.push("skills");
            skillsEnabled = builder
                    .comment("Whether a relic with an active half can spend lucidity on it.")
                    .define("enabled", true);
            skillCooldownTicks = builder
                    .comment("Ticks one ability waits before it can be used again.")
                    .defineInRange("cooldownTicks", 100, 0, 7200);
            foldStepCost = builder.comment("Lucidity a fold step costs.")
                    .defineInRange("foldStepCost", 3, 0, 100);
            foldStepDistance = builder.comment("How far a fold step reaches, in blocks.")
                    .defineInRange("foldStepDistance", 3, 1, 16);
            honeyMendCost = builder.comment("Lucidity denying a wound costs.")
                    .defineInRange("honeyMendCost", 2, 0, 100);
            honeyMendHeal = builder.comment("Health restored by denying a wound.")
                    .defineInRange("honeyMendHeal", 4.0, 0.0, 1024.0);
            silenceVeilCost = builder.comment("Lucidity pulling the silence blanket over yourself costs.")
                    .defineInRange("silenceVeilCost", 2, 0, 100);
            silenceVeilSeconds = builder.comment("Seconds of invisibility the silence blanket buys.")
                    .defineInRange("silenceVeilSeconds", 8, 1, 120);
            builder.pop();

            builder.push("leads");
            leadsSearchRadiusChunks = builder
                    .comment("How far, in chunks, a coordinate entry searches when it names no radius of its own.")
                    .defineInRange("searchRadiusChunks", 96, 1, 1024);
            leadsSkipExistingChunks = builder
                    .comment("Only look in chunks that already exist; false searches like /locate and may build some.")
                    .define("skipExistingChunks", false);
            builder.pop();
        }
    }
}
