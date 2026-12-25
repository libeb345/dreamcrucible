package com.dreamcrucible.event;

import com.dreamcore.api.DreamSettledEvent;
import com.dreamcore.data.PlayerDreamData;
import com.dreamcore.narration.DreamScript;
import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.advancement.Advancements;
import com.dreamcrucible.config.CrucibleConfig;
import com.dreamcrucible.content.Leads;
import com.dreamcrucible.content.Leads.Place;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.util.List;
import java.util.Optional;

/**
 * A coordinate solved in a deep dream becomes a place.
 *
 * <p>The dream says "an abandoned mineshaft, right about here"; the world is asked where the nearest
 * one actually is, and that answer is what the codex, {@code /dream lead} and the arrival check work
 * from. This is the structure search {@code /locate} performs, run once per entry, so the payoff is a
 * real walk instead of a line of text.
 */
@EventBusSubscriber(modid = DreamCrucible.MODID)
public final class LeadEvents {

    private LeadEvents() {
    }

    @SubscribeEvent
    public static void onDreamSettled(DreamSettledEvent event) {
        DreamScript script = event.getScript();
        if (!script.hasKnowledge()) {
            return;
        }
        Place place = Leads.find(script.knowledgeKey()).orElse(null);
        if (place == null) {
            return;
        }
        ServerPlayer player = event.getPlayer();
        PlayerDreamData data = PlayerDreamData.load(player);
        // A second dream about the same pair keeps the place already found.
        if (data.lead(place.pairKey()).isPresent()) {
            return;
        }
        resolve(player, data, place);
    }

    /**
     * Asks the named dimension where the nearest instance of the named structure is.
     *
     * @return true when a place was found and written into the player's leads
     */
    public static boolean resolve(ServerPlayer player, PlayerDreamData data, Place place) {
        ResourceLocation dimensionId = ResourceLocation.tryParse(place.dimension());
        ServerLevel level = dimensionId == null ? null
                : player.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimensionId));
        if (level == null) {
            DreamCrucible.LOGGER.warn("lead {} names dimension {}, which is not available",
                    place.pairKey(), place.dimension());
            player.sendSystemMessage(Component.translatable("dreamcrucible.msg.lead.nowhere")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return false;
        }
        BlockPos origin = level == player.level()
                ? player.blockPosition()
                : new BlockPos(player.getBlockX(), level.getSeaLevel(), player.getBlockZ());
        BlockPos found = locate(level, place, origin).orElse(null);
        if (found == null) {
            player.sendSystemMessage(Component.translatable("dreamcrucible.msg.lead.blank")
                    .withStyle(ChatFormatting.DARK_GRAY));
            data.addJournal(List.of(Component.translatable("dreamcrucible.journal.lead.blank")));
            data.save(player);
            return false;
        }
        data.putLead(new PlayerDreamData.Lead(place.pairKey(), place.dimension(),
                found.getX(), found.getY(), found.getZ(), place.label(), false));
        Component line = foundLine(player, level, place, found);
        data.addJournal(List.of(line));
        data.save(player);
        player.sendSystemMessage(line.copy().withStyle(ChatFormatting.GOLD));
        Advancements.award(player, "first_lead");
        return true;
    }

    /**
     * The lookup itself: the nearest instance of the entry's structure around {@code origin}. Public so
     * {@code /dreamtest lead} can check the search on a server with nobody logged in.
     */
    public static Optional<BlockPos> locate(ServerLevel level, Place place, BlockPos origin) {
        ResourceLocation structureId = ResourceLocation.tryParse(place.structure());
        if (structureId == null) {
            return Optional.empty();
        }
        TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, structureId);
        Optional<Registry<Structure>> registry = level.registryAccess().registry(Registries.STRUCTURE);
        if (registry.isEmpty() || registry.get().getTag(tag).isEmpty()) {
            // A pack that names a tag nothing is in would otherwise search the world for nothing.
            DreamCrucible.LOGGER.warn("lead {} names structure tag {}, which is empty; no place found",
                    place.pairKey(), structureId);
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(level.findNearestMapStructure(tag, origin,
                    Math.max(1, place.radiusChunks()),
                    CrucibleConfig.b(CrucibleConfig.VALUES.leadsSkipExistingChunks)));
        } catch (RuntimeException e) {
            DreamCrucible.LOGGER.error("cannot search for {} near {}", structureId, origin, e);
            return Optional.empty();
        }
    }

    /** "an abandoned mineshaft, 705 blocks to the south-east" — or just the coordinates if elsewhere. */
    private static Component foundLine(ServerPlayer player, ServerLevel level, Place place, BlockPos found) {
        Component label = Component.translatableWithFallback(place.label(), place.label());
        if (!level.dimension().equals(player.level().dimension())) {
            return Component.translatable("dreamcrucible.msg.lead.found_elsewhere", label,
                    com.dreamcore.dream.Leads.dimensionName(place.dimension()), found.getX(), found.getZ());
        }
        return Component.translatable("dreamcrucible.msg.lead.found", label, found.getX(), found.getZ(),
                com.dreamcore.dream.Leads.walk(found.getX() - player.getBlockX(),
                        found.getZ() - player.getBlockZ()));
    }
}
