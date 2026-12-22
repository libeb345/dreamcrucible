package com.dreamcrucible.event;

import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.config.CrucibleConfig;
import com.dreamcrucible.content.ModTags;
import com.dreamcrucible.run.RunSession;
import com.dreamcore.api.DreamCoreApi;
import com.dreamcore.config.DreamConfig;
import com.dreamcore.api.DreamSettledEvent;
import com.dreamcore.data.PlayerDreamData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Thirty-six daytime experiences become thirty-six memory tags: twenty that only happen on the days
 * worth remembering, ten that happen on any quiet afternoon, and six that happen when you do nothing
 * at all.
 *
 * Every hook is a vanilla event, never a quest: nothing is asked of the player, so whatever the day
 * already looked like is what tonight's dream is made of.
 *
 * All the bookkeeping lives in one {@link Tracker} per player, reset when the day rolls over and
 * dropped when the player leaves, so no count can leak across days or across sessions.
 */
@EventBusSubscriber(modid = DreamCrucible.MODID)
public final class CaptureEvents {


    private static final Map<UUID, Tracker> TRACKERS = new HashMap<>();

    private static long ticks;

    /**
     * One player's day so far. Everything is reset by {@link #tracker} when {@code day} moves on, and
     * the "awarded" flags keep a threshold from firing on every frame once it is crossed.
     */
    private static final class Tracker {
        long day = Long.MIN_VALUE;
        int logs;
        int stone;
        int harvested;
        double walked;
        int blocksBroken;
        int itemsCrafted;
        boolean loggedAward;
        boolean stoneAward;
        boolean harvestAward;
        boolean walkedAward;
        boolean idleChecked;

        double sampleX;
        double sampleZ;
        boolean sampled;

        double stillX;
        double stillZ;
        int stillSeconds;
        int skySeconds;
        int fireSeconds;
        int rainSeconds;
        /** Counts sample ticks, so the block scan behind "sat by a fire" runs once every five seconds. */
        int quietSkip;
        boolean dayNapAward;

        double cartX;
        double cartZ;
        double cartDistance;
        boolean cartSampled;

        long lavaDeadline;
        boolean firstNightOut;
    }

    private CaptureEvents() {
    }

    /**
     * Nothing that happens inside the walkable dream is a memory of the day: walking around an arena is
     * not walking a thousand blocks, and standing still in one is not an afternoon by the fire.
     */
    private static boolean inDream(ServerPlayer player) {
        return player.level().dimension().equals(RunSession.DREAM);
    }

    private static Tracker tracker(ServerPlayer player) {
        Tracker tracker = TRACKERS.get(player.getUUID());
        if (tracker == null) {
            tracker = new Tracker();
            tracker.sampled = true;
            tracker.sampleX = tracker.stillX = player.getX();
            tracker.sampleZ = tracker.stillZ = player.getZ();
            TRACKERS.put(player.getUUID(), tracker);
        }
        long day = PlayerDreamData.dayOf(player.level().getDayTime());
        if (tracker.day != day) {
            tracker.day = day;
            tracker.logs = 0;
            tracker.stone = 0;
            tracker.harvested = 0;
            tracker.walked = 0;
            tracker.blocksBroken = 0;
            tracker.itemsCrafted = 0;
            tracker.loggedAward = false;
            tracker.stoneAward = false;
            tracker.harvestAward = false;
            tracker.walkedAward = false;
            tracker.idleChecked = false;
            tracker.stillSeconds = 0;
            tracker.skySeconds = 0;
            tracker.fireSeconds = 0;
            tracker.rainSeconds = 0;
            tracker.quietSkip = 0;
            tracker.dayNapAward = false;
        }
        return tracker;
    }

    /**
     * A sleep that skipped the night in a single tick is never seen by the per-second poll, so a
     * daytime nap is noticed at the moment the bed accepts it instead.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCanSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() == null && event.getEntity() instanceof ServerPlayer player
                && player.level().isDay()) {
            DreamCoreApi.award(player, "slept_day");
        }
    }

    // ---- animals -------------------------------------------------------------

    @SubscribeEvent
    public static void onTame(AnimalTameEvent event) {
        if (event.getAnimal() instanceof Wolf && event.getTamer() instanceof ServerPlayer player) {
            DreamCoreApi.award(player, "wolf_tamed");
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        Entity dead = event.getEntity();
        if (dead instanceof Wolf wolf && wolf.isTame() && wolf.getOwner() instanceof ServerPlayer owner) {
            DreamCoreApi.award(owner, "wolf_died");
        }
        if (dead instanceof Raider && event.getSource().getEntity() instanceof ServerPlayer killer) {
            DreamCoreApi.award(killer, "raid_survive");
        }
    }

    // ---- dangers you walked away from ---------------------------------------

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isDeadOrDying()) {
            return;
        }
        var source = event.getSource();
        if (source.is(DamageTypes.LAVA)) {
            tracker(player).lavaDeadline = ticks + CrucibleConfig.i(CrucibleConfig.VALUES.lavaGraceTicks);
        } else if (source.is(DamageTypes.DROWN)) {
            DreamCoreApi.award(player, "drowned_deep");
        } else if (source.is(DamageTypes.LIGHTNING_BOLT)) {
            DreamCoreApi.award(player, "thunderstruck");
        } else if (source.is(DamageTypes.FALL)) {
            DreamCoreApi.award(player, "fall_hurt");
        } else if (source.getEntity() instanceof Bee) {
            DreamCoreApi.award(player, "bee_sting");
        } else if (source.getEntity() instanceof Warden) {
            DreamCoreApi.award(player, "ancient_city");
        }
    }

    // ---- what you brought home ----------------------------------------------

    @SubscribeEvent
    public static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack smelted = event.getSmelting();
        if (smelted.is(Items.IRON_INGOT)) {
            DreamCoreApi.award(player, "first_iron");
        }
        if (smelted.is(ModTags.COOKED_FOOD)) {
            DreamCoreApi.award(player, "cooked");
        }
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DreamCoreApi.award(player, "village_trade");
        }
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack stack = event.getItem();
        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            DreamCoreApi.award(player, "golden_apple");
        } else if (stack.is(Items.ENDER_PEARL)) {
            DreamCoreApi.award(player, "ender_pearl");
        }
    }

    /**
     * A caught fish, not a fish that happened to be lying on the ground. Picking one out of a chest or
     * off a mod's fish farm is not fishing, and a pack with a hundred food mods makes that difference
     * impossible to miss.
     */
    @SubscribeEvent
    public static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        for (ItemStack stack : event.getDrops()) {
            if (stack.is(ItemTags.FISHES)) {
                DreamCoreApi.award(player, "fishing");
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack stack = event.getOriginalStack();
        if (stack.is(Items.DIAMOND)) {
            DreamCoreApi.award(player, "first_diamond");
        }
        if (stack.is(ModTags.HARVESTABLE)) {
            Tracker tracker = tracker(player);
            tracker.harvested += stack.getCount();
            if (!tracker.harvestAward && tracker.harvested >= CrucibleConfig.i(CrucibleConfig.VALUES.harvestForADay)) {
                tracker.harvestAward = true;
                DreamCoreApi.award(player, "harvest");
            }
        }
    }

    // ---- where you went ------------------------------------------------------

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTo().equals(Level.NETHER)) {
            DreamCoreApi.award(player, "nether_entry");
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getExplosion().getDirectSourceEntity() instanceof Creeper creeper)) {
            return;
        }
        BlockPos center = creeper.blockPosition();
        for (ServerPlayer player : level.players()) {
            BlockPos respawn = player.getRespawnPosition();
            double radius = CrucibleConfig.d(CrucibleConfig.VALUES.creeperHomeRadius);
            if (respawn != null && level.dimension().equals(player.getRespawnDimension())
                    && respawn.distSqr(center) <= radius * radius) {
                DreamCoreApi.award(player, "creeper_home");
            }
        }
    }

    // ---- per-tick bookkeeping ----------------------------------------------

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!DreamConfig.captureEnabled()) {
            return;
        }
        ticks++;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (inDream(player)) {
                continue;
            }
            // Touch the tracker first: walking and standing still are tracked with no event to open them.
            Tracker tracker = tracker(player);
            resolveLavaEscape(player, tracker);
            if (ticks % 20 != 0) {
                continue;
            }
            trackMinecart(player, tracker);
            trackWalking(player, tracker);
            trackQuiet(player, tracker);
            if (ticks % 200 == 0) {
                trackLost(player);
                trackFirstNight(player, tracker);
                trackIdleDay(player, tracker);
            }
        }
    }

    private static void resolveLavaEscape(ServerPlayer player, Tracker tracker) {
        if (tracker.lavaDeadline == 0 || player.isInLava()) {
            return;
        }
        if (player.isAlive() && ticks <= tracker.lavaDeadline) {
            DreamCoreApi.award(player, "lava_escape");
        }
        tracker.lavaDeadline = 0;
    }

    private static void trackMinecart(ServerPlayer player, Tracker tracker) {
        if (!(player.getVehicle() instanceof AbstractMinecart cart)) {
            tracker.cartSampled = false;
            tracker.cartDistance = 0.0;
            return;
        }
        if (!tracker.cartSampled) {
            tracker.cartSampled = true;
            tracker.cartX = cart.getX();
            tracker.cartZ = cart.getZ();
            return;
        }
        double moved = Math.hypot(cart.getX() - tracker.cartX, cart.getZ() - tracker.cartZ);
        tracker.cartX = cart.getX();
        tracker.cartZ = cart.getZ();
        // A jump this large is a teleport out of the cart, not a ride.
        if (moved > CrucibleConfig.d(CrucibleConfig.VALUES.cartSampleLimit)) {
            return;
        }
        tracker.cartDistance += moved;
        if (tracker.cartDistance >= CrucibleConfig.d(CrucibleConfig.VALUES.cartForARide)) {
            tracker.cartDistance = 0.0;
            DreamCoreApi.award(player, "minecart");
        }
    }

    /** Ordinary walking: a thousand blocks in one day is its own kind of experience. */
    private static void trackWalking(ServerPlayer player, Tracker tracker) {
        double x = player.getX();
        double z = player.getZ();
        if (!tracker.sampled) {
            tracker.sampled = true;
            tracker.sampleX = x;
            tracker.sampleZ = z;
            return;
        }
        double moved = Math.hypot(x - tracker.sampleX, z - tracker.sampleZ);
        tracker.sampleX = x;
        tracker.sampleZ = z;
        if (moved > CrucibleConfig.d(CrucibleConfig.VALUES.walkSampleLimit)) {
            return;
        }
        tracker.walked += moved;
        if (!tracker.walkedAward && tracker.walked >= CrucibleConfig.i(CrucibleConfig.VALUES.walkForADay)) {
            tracker.walkedAward = true;
            DreamCoreApi.award(player, "walked_far");
        }
    }

    private static void trackLost(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || !level.dimension().equals(ServerLevel.OVERWORLD)) {
            return;
        }
        if (!level.isNight()) {
            return;
        }
        if (player.blockPosition().distSqr(level.getSharedSpawnPos()) < CrucibleConfig.d(CrucibleConfig.VALUES.lostDistance) * CrucibleConfig.d(CrucibleConfig.VALUES.lostDistance)) {
            return;
        }
        boolean hasWayHome = player.getInventory()
                .contains(stack -> stack.is(Items.COMPASS) || stack.is(Items.MAP) || stack.is(Items.FILLED_MAP));
        if (!hasWayHome) {
            DreamCoreApi.award(player, "lost");
        }
    }

    private static void trackFirstNight(ServerPlayer player, Tracker tracker) {
        if (tracker.firstNightOut || !(player.level() instanceof ServerLevel level)
                || !level.dimension().equals(ServerLevel.OVERWORLD)) {
            return;
        }
        long dayTime = level.getDayTime();
        if (dayTime > PlayerDreamData.TICKS_PER_DAY && PlayerDreamData.timeOfDay(dayTime)
                < CrucibleConfig.i(CrucibleConfig.VALUES.firstNightWindowTicks)) {
            tracker.firstNightOut = true;
            DreamCoreApi.award(player, "first_night");
        }
    }

    // ---- an ordinary day ----------------------------------------------------

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative() || inDream(player)) {
            return;
        }
        Tracker tracker = tracker(player);
        tracker.blocksBroken++;
        var state = event.getState();
        if (state.is(BlockTags.LOGS)) {
            tracker.logs++;
            if (!tracker.loggedAward && tracker.logs >= CrucibleConfig.i(CrucibleConfig.VALUES.logsForADay)) {
                tracker.loggedAward = true;
                DreamCoreApi.award(player, "wood_chopped");
            }
        } else if (state.is(ModTags.DREAM_STONE)) {
            tracker.stone++;
            if (!tracker.stoneAward && tracker.stone >= CrucibleConfig.i(CrucibleConfig.VALUES.stoneForADay)) {
                tracker.stoneAward = true;
                DreamCoreApi.award(player, "stone_mined");
            }
        }
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getCrafting().isEmpty()
                && !player.isCreative() && !inDream(player)) {
            tracker(player).itemsCrafted++;
            DreamCoreApi.award(player, "crafted");
        }
    }

    @SubscribeEvent
    public static void onPlant(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isCreative()
                && event.getPlacedBlock().getBlock() instanceof CropBlock) {
            DreamCoreApi.award(player, "farm_planted");
        }
    }

    @SubscribeEvent
    public static void onBreed(BabyEntitySpawnEvent event) {
        if (event.getCausedByPlayer() instanceof ServerPlayer player && event.getParentA() instanceof Animal) {
            DreamCoreApi.award(player, "animal_bred");
        }
    }

    @SubscribeEvent
    public static void onShear(PlayerInteractEvent.EntityInteract event) {
        // Right-clicking a sheep with shears is not shearing when there is no wool on it: that click
        // is how a player feeds or breeds the flock, and it must not read as the day's one good deed.
        if (event.getEntity() instanceof ServerPlayer player
                && event.getTarget() instanceof Sheep sheep
                && sheep.readyForShearing()
                && event.getItemStack().is(Items.SHEARS)) {
            DreamCoreApi.award(player, "sheared");
        }
    }

    // ---- doing nothing at all ----------------------------------------------

    private static boolean nearFire(ServerPlayer player) {
        Level level = player.level();
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 2, 3))) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_CAMPFIRE)
                    || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.LANTERN)) {
                return true;
            }
        }
        return false;
    }

    /** Seconds spent not moving, looking up, near a fire, or in the rain. */
    private static void trackQuiet(ServerPlayer player, Tracker tracker) {
        double x = player.getX();
        double z = player.getZ();
        if (player.isSleeping()) {
            // Lying in bed all night is not an afternoon spent standing still, and a bed is not a fire:
            // only the daytime nap is a memory here.
            tracker.stillSeconds = 0;
            tracker.skySeconds = 0;
            tracker.fireSeconds = 0;
            tracker.rainSeconds = 0;
            tracker.stillX = x;
            tracker.stillZ = z;
            if (!tracker.dayNapAward && player.level().isDay()) {
                tracker.dayNapAward = true;
                DreamCoreApi.award(player, "slept_day");
            }
            return;
        }
        tracker.stillSeconds = Math.hypot(x - tracker.stillX, z - tracker.stillZ) < 0.15
                ? tracker.stillSeconds + 1 : 0;
        tracker.stillX = x;
        tracker.stillZ = z;
        if (tracker.stillSeconds == CrucibleConfig.i(CrucibleConfig.VALUES.stillSeconds)) {
            DreamCoreApi.award(player, "stood_still");
        }

        tracker.skySeconds = player.getXRot() < -55.0F ? tracker.skySeconds + 1 : 0;
        if (tracker.skySeconds == CrucibleConfig.i(CrucibleConfig.VALUES.skySeconds)) {
            DreamCoreApi.award(player, "watched_sky");
        }

        // A fire is checked by walking a small volume of blocks, and a sky check walks the heightmap;
        // both are stable over seconds, so they are sampled one tick in five and counted as five.
        tracker.quietSkip++;
        if (tracker.quietSkip >= 5) {
            tracker.quietSkip = 0;
            tracker.fireSeconds = nearFire(player) ? tracker.fireSeconds + 5 : 0;
            if (tracker.fireSeconds >= CrucibleConfig.i(CrucibleConfig.VALUES.fireSeconds)) {
                DreamCoreApi.award(player, "sat_by_fire");
            }

            boolean inRain = player.level().isRaining() && player.level().canSeeSky(player.blockPosition());
            tracker.rainSeconds = inRain ? tracker.rainSeconds + 5 : 0;
            if (tracker.rainSeconds >= CrucibleConfig.i(CrucibleConfig.VALUES.rainSeconds)) {
                DreamCoreApi.award(player, "rained_on");
            }
        }
    }

    /** A whole day with no mining, no crafting and almost no walking. */
    private static void trackIdleDay(ServerPlayer player, Tracker tracker) {
        if (tracker.idleChecked || !(player.level() instanceof ServerLevel level)
                || !level.dimension().equals(ServerLevel.OVERWORLD)) {
            return;
        }
        long time = PlayerDreamData.timeOfDay(level.getDayTime());
        if (time < CrucibleConfig.i(CrucibleConfig.VALUES.idleCheckStart)
                || time > CrucibleConfig.i(CrucibleConfig.VALUES.idleCheckEnd)) {
            return;
        }
        tracker.idleChecked = true;
        if (tracker.blocksBroken == 0 && tracker.itemsCrafted == 0 && tracker.walked < CrucibleConfig.d(CrucibleConfig.VALUES.idleWalkLimit)) {
            DreamCoreApi.award(player, "idle_day");
        }
    }

    // ---- meta: three nights in a row ---------------------------------------

    @SubscribeEvent
    public static void onSettled(DreamSettledEvent event) {
        if (PlayerDreamData.load(event.getPlayer()).sleepStreak() >= 3) {
            DreamCoreApi.award(event.getPlayer(), "long_sleep");
        }
    }

    // ---- lifecycle ----------------------------------------------------------

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TRACKERS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TRACKERS.clear();
        ticks = 0;
    }
}
