package com.dreamcrucible.run;

import com.dreamcore.content.Affinity;
import com.dreamcrucible.config.CrucibleConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds one layer of the dream: three by three rooms, one bell in the middle, a well that goes
 * deeper, an altar with a relic, and a handful of places for things to stand.
 *
 * Built at runtime rather than from structure templates, so a layer costs nothing to generate and
 * every theme is the same geometry wearing different stone.
 *
 * <p>Blocks go in with client updates and no neighbour updates: the arena is built into empty space,
 * so there is no shape to correct. Light is not a flag any more — {@code ServerLevel} relays every
 * client update to its light engine, so the lanterns light the layer as it is placed.
 */
public final class ArenaBuilder {

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS;

    public record Arena(BlockPos entrance, BlockPos bell, BlockPos well, BlockPos altar, List<BlockPos> spawnPoints,
                        BlockPos bossSpot) {
    }

    private record Palette(BlockState floor, BlockState wall, BlockState accent, BlockState light) {
        private static Palette of(Block floor, Block wall, Block accent, Block light) {
            return new Palette(floor.defaultBlockState(), wall.defaultBlockState(),
                    accent.defaultBlockState(), light.defaultBlockState());
        }
    }

    private ArenaBuilder() {
    }

    private static Palette paletteFor(Affinity affinity) {
        return switch (affinity) {
            case FIRE -> Palette.of(Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.SOUL_LANTERN);
            case BEAST -> Palette.of(Blocks.COARSE_DIRT, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSS_BLOCK, Blocks.LANTERN);
            case STONE -> Palette.of(Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.CHISELED_DEEPSLATE, Blocks.LANTERN);
            case VOID -> Palette.of(Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.SCULK, Blocks.SOUL_LANTERN);
            case BLOOM -> Palette.of(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.LANTERN);
            case HOME -> Palette.of(Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.CHISELED_BOOKSHELF, Blocks.LANTERN);
        };
    }

    /** Footprint of one layer, so callers can box in what they spawned. */
    public static int footprint() {
        return CrucibleConfig.i(CrucibleConfig.VALUES.roomsPerSide)
                * CrucibleConfig.i(CrucibleConfig.VALUES.roomSize);
    }

    public static Arena build(ServerLevel level, BlockPos origin, Affinity affinity, int layer, long seed,
                              BlockState bell, BlockState well, BlockState altar) {
        RandomSource rng = RandomSource.create(seed ^ (layer * 0x9E3779B9L));
        Palette palette = paletteFor(affinity);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int rooms = CrucibleConfig.i(CrucibleConfig.VALUES.roomsPerSide);
        int cell = CrucibleConfig.i(CrucibleConfig.VALUES.roomSize);
        int height = CrucibleConfig.i(CrucibleConfig.VALUES.roomHeight);

        for (int gx = 0; gx < rooms; gx++) {
            for (int gz = 0; gz < rooms; gz++) {
                buildRoom(level, cursor, origin, gx, gz, palette, cell, height);
            }
        }
        for (int gx = 0; gx < rooms; gx++) {
            for (int gz = 0; gz < rooms; gz++) {
                if (gx < rooms - 1) {
                    carveDoor(level, cursor, origin.offset((gx + 1) * cell, 0, gz * cell + cell / 2), true);
                }
                if (gz < rooms - 1) {
                    carveDoor(level, cursor, origin.offset(gx * cell + cell / 2, 0, (gz + 1) * cell), false);
                }
            }
        }

        BlockPos center = origin.offset(cell + cell / 2, 0, cell + cell / 2);
        level.setBlock(center, bell, PLACE_FLAGS);

        List<int[]> corners = new ArrayList<>(List.of(new int[]{0, 0}, new int[]{rooms - 1, 0},
                new int[]{0, rooms - 1}, new int[]{rooms - 1, rooms - 1}));
        int[] altarCell = corners.remove(rng.nextInt(corners.size()));
        int[] wellCell = corners.remove(rng.nextInt(corners.size()));
        BlockPos altarPos = origin.offset(altarCell[0] * cell + cell / 2, 0, altarCell[1] * cell + cell / 2);
        BlockPos wellPos = origin.offset(wellCell[0] * cell + cell / 2, 0, wellCell[1] * cell + cell / 2);
        level.setBlock(altarPos, altar, PLACE_FLAGS);
        level.setBlock(wellPos.below(), well, PLACE_FLAGS);
        level.setBlock(wellPos, Blocks.AIR.defaultBlockState(), PLACE_FLAGS);

        List<BlockPos> spawnPoints = new ArrayList<>(corners.size() + 2);
        for (int[] corner : corners) {
            spawnPoints.add(origin.offset(corner[0] * cell + cell / 2, 0, corner[1] * cell + cell / 2));
        }
        spawnPoints.add(origin.offset(cell / 2, 0, cell + cell / 2));
        spawnPoints.add(origin.offset(cell * 2 + cell / 2, 0, cell + cell / 2));

        BlockPos entrance = origin.offset(cell / 2, 0, cell / 2);
        // The far room, not the centre: the centre already holds the bell and would spawn the boss inside it.
        BlockPos bossSpot = origin.offset(cell + cell / 2, 0, cell * 2 + cell / 2);
        return new Arena(entrance, center, wellPos, altarPos, spawnPoints, bossSpot);
    }

    private static void buildRoom(ServerLevel level, BlockPos.MutableBlockPos cursor, BlockPos origin,
                                  int gx, int gz, Palette palette, int cell, int height) {
        int baseX = origin.getX() + gx * cell;
        int baseY = origin.getY();
        int baseZ = origin.getZ() + gz * cell;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dx = 0; dx < cell; dx++) {
            boolean edgeX = dx == 0 || dx == cell - 1;
            for (int dz = 0; dz < cell; dz++) {
                boolean edge = edgeX || dz == 0 || dz == cell - 1;
                place(level, cursor, baseX + dx, baseY - 1, baseZ + dz, palette.floor());
                for (int dy = 0; dy < height; dy++) {
                    BlockState state;
                    if (dy == height - 1 || edge) {
                        state = ((dx + dz + dy) % 7 == 0) ? palette.accent() : palette.wall();
                    } else {
                        state = air;
                    }
                    place(level, cursor, baseX + dx, baseY + dy, baseZ + dz, state);
                }
            }
        }
        place(level, cursor, baseX + cell / 2, baseY + height - 2, baseZ + cell / 2, palette.light());
        place(level, cursor, baseX + 2, baseY + 1, baseZ + 2, palette.accent());
        place(level, cursor, baseX + cell - 3, baseY + 1, baseZ + cell - 3, palette.accent());
    }

    /**
     * Cuts a doorway between two rooms.
     *
     * <p>Each room builds its own four walls, so a boundary between two cells is two blocks thick:
     * the wall at {@code wall} and the one immediately back toward the first room. Cutting only the
     * facing plane leaves the other one standing and seals the entrance room; both are opened here.
     *
     * @param openingAlongZ true when the wall runs along X, so the doorway spreads along Z
     */
    private static void carveDoor(ServerLevel level, BlockPos.MutableBlockPos cursor, BlockPos wall,
                                  boolean openingAlongZ) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dy = 0; dy < 3; dy++) {
            for (int d = -1; d <= 1; d++) {
                int x = openingAlongZ ? wall.getX() : wall.getX() + d;
                int z = openingAlongZ ? wall.getZ() + d : wall.getZ();
                place(level, cursor, x, wall.getY() + dy, z, air);
                int backX = openingAlongZ ? x - 1 : x;
                int backZ = openingAlongZ ? z : z - 1;
                place(level, cursor, backX, wall.getY() + dy, backZ, air);
            }
        }
    }

    private static void place(ServerLevel level, BlockPos.MutableBlockPos cursor, int x, int y, int z, BlockState state) {
        level.setBlock(cursor.set(x, y, z), state, PLACE_FLAGS);
    }
}
