package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static com.starsleap.townmarket.TownChapterRules.*;

/** The generator and the server repair the exact same small, reserved footprint. */
record TownWorksPlot(Project project, BlockPos entry, Direction inward) {
    static final int HALF_WIDTH = 5;
    static final int LENGTH = 15;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState WOOD = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState RAIL = Blocks.SPRUCE_FENCE.defaultBlockState();
    private static final BlockState FOOT = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState POST = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    private static final BlockState BARRIER = Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState();

    record Cell(BlockPos pos, BlockState open, BlockState building, BlockState done) {
        BlockState at(Phase phase) {
            return switch (phase) {
                case OPEN, FUNDED -> open;
                case BUILDING -> building;
                case DONE -> done;
            };
        }

        boolean matches(BlockState actual, Phase phase) {
            BlockState expected = at(phase);
            if (expected.isAir()) return actual.isAir();
            // The visual arms of a fence reconnect on neighbor updates, but never accept waterlogged rails.
            if (expected.is(Blocks.SPRUCE_FENCE)) return actual.is(Blocks.SPRUCE_FENCE) && actual.getFluidState().isEmpty();
            return actual == expected;
        }
    }

    String key() { return "works:" + project.name() + ":" + inward.getName(); }

    static TownWorksPlot find(Map<String, BlockPos> posts, Project project) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos entry = posts.get("works:" + project.name() + ":" + direction.getName());
            if (entry != null) return new TownWorksPlot(project, entry, direction);
        }
        return null;
    }

    BlockPos at(int x, int y, int z) {
        return entry.relative(inward.getClockWise(), x).relative(inward, z).offset(0, y, 0);
    }

    BlockPos desk() { return at(3, 1, 3); }
    BlockPos workSpot() { return at(project == Project.BRIDGE ? 0 : -1, 1, project == Project.BRIDGE ? 3 : 6); }
    BlockPos secondWorkSpot() { return at(project == Project.BRIDGE ? 4 : 1, 1, project == Project.BRIDGE ? 8 : 9); }
    BlockPos restSpot() { return at(4, 1, 13); }

    BlockState paving(int x, int z) {
        if (project == Project.BRIDGE && channel(x, z)) return AIR;
        if (Math.abs(x) == HALF_WIDTH && z > 1 && z < LENGTH - 1) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (Math.abs(x) == 4 || z == 2 || z == LENGTH) return FOOT;
        if (x == 0 && z > 10 && z < 14) return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        return STONE;
    }

    boolean channel(int x, int z) { return Math.abs(x) <= 3 && z >= 5 && z <= 9; }

    List<Cell> cells() {
        List<Cell> result = new ArrayList<>();
        if (project == Project.BRIDGE) {
            for (int x = -4; x <= 4; x++) {
                for (int z = 4; z <= 10; z++) {
                    BlockState water = channel(x, z) ? WATER : STONE;
                    fixed(result, x, -2, z, STONE);
                    fixed(result, x, -1, z, water);
                    boolean deck = Math.abs(x) <= 2 && channel(x, z);
                    result.add(new Cell(at(x, 0, z), paving(x, z), deck && (z == 5 || z == 9) ? WOOD : paving(x, z),
                            deck ? WOOD : paving(x, z)));
                    boolean rail = Math.abs(x) == 2 && z >= 4 && z <= 10;
                    boolean cordon = Math.abs(x) <= 1 && (z == 4 || z == 10);
                    BlockState railState = rail ? rail() : AIR;
                    result.add(new Cell(at(x, 1, z), cordon ? BARRIER : z == 4 || z == 10 ? railState : AIR,
                            cordon ? BARRIER : z <= 5 || z >= 9 ? railState : AIR, railState));
                    fixed(result, x, 2, z, AIR);
                    fixed(result, x, 3, z, AIR);
                }
            }
        } else {
            for (int z = 4; z <= 12; z++) {
                for (int x = -1; x <= 1; x++) {
                    fixed(result, x, 0, z, paving(x, z));
                    fixed(result, x, 1, z, AIR);
                    fixed(result, x, 2, z, AIR);
                }
            }
            for (int[] lamp : new int[][]{{-2, 5}, {2, 8}, {-2, 11}}) {
                int x = lamp[0], z = lamp[1];
                fixed(result, x, 0, z, paving(x, z));
                fixed(result, x, 1, z, FOOT);
                result.add(new Cell(at(x, 2, z), AIR, POST, POST));
                result.add(new Cell(at(x, 3, z), AIR, AIR, LANTERN));
            }
        }
        return List.copyOf(result);
    }

    static boolean matches(List<Cell> cells, Function<BlockPos, BlockState> actual, Phase from, Phase to) {
        return firstConflict(cells, actual, from, to) == null;
    }

    static Cell firstConflict(List<Cell> cells, Function<BlockPos, BlockState> actual, Phase from, Phase to) {
        for (Cell cell : cells) {
            BlockState state = actual.apply(cell.pos());
            // 'to' makes a partial world save replayable. A third state is never overwritten.
            if (!cell.matches(state, from) && !cell.matches(state, to)) return cell;
        }
        return null;
    }

    private BlockState rail() {
        return switch (inward.getAxis()) {
            case X -> RAIL.setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true);
            default -> RAIL.setValue(FenceBlock.NORTH, true).setValue(FenceBlock.SOUTH, true);
        };
    }

    private void fixed(List<Cell> result, int x, int y, int z, BlockState state) {
        result.add(new Cell(at(x, y, z), state, state, state));
    }
}
