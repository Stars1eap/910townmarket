package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A fixed, independently saved texture tile. No neighbouring chunk is queried to draw it. */
public record TownEmblemTile(int width, int height, int column, int row) {
    public static final int MAX_SIZE = 16;
    public static final TownEmblemTile SINGLE = new TownEmblemTile(1, 1, 0, 0);

    public TownEmblemTile {
        if (width < 1 || height < 1 || width > MAX_SIZE || height > MAX_SIZE
                || column < 0 || row < 0 || column >= width || row >= height) {
            throw new IllegalArgumentException("Invalid emblem tile");
        }
    }

    public float u0() { return (float) column / width; }
    public float v0() { return (float) row / height; }
    public float u1() { return (float) (column + 1) / width; }
    public float v1() { return (float) (row + 1) / height; }

    public static Direction right(Direction front) {
        return front.getAxis().isHorizontal() ? front.getCounterClockWise() : Direction.EAST;
    }

    public static Direction down(Direction front) {
        return switch (front) {
            case UP -> Direction.SOUTH;
            case DOWN -> Direction.NORTH;
            default -> Direction.DOWN;
        };
    }

    static int project(BlockPos delta, Direction axis) {
        return delta.getX() * axis.getStepX() + delta.getY() * axis.getStepY() + delta.getZ() * axis.getStepZ();
    }

    static Rectangle fromCorners(BlockPos first, BlockPos second, Direction front) {
        BlockPos delta = second.subtract(first);
        if (project(delta, front) != 0) return null;
        Direction right = right(front), down = down(front);
        int horizontal = project(delta, right), vertical = project(delta, down);
        if (Math.abs(horizontal) >= MAX_SIZE || Math.abs(vertical) >= MAX_SIZE) return null;
        BlockPos topLeft = first.relative(right, Math.min(0, horizontal)).relative(down, Math.min(0, vertical));
        return new Rectangle(topLeft, front, Math.abs(horizontal) + 1, Math.abs(vertical) + 1);
    }

    record Rectangle(BlockPos topLeft, Direction front, int width, int height) {
        BlockPos target(int column, int row) {
            return topLeft.relative(right(front), column).relative(down(front), row).relative(front);
        }
    }
}
