package com.starsleap.townmarket;

import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class TownEmblemItem extends BlockItem {
    private final boolean seal;

    TownEmblemItem(Block block, Properties properties, boolean seal) {
        super(block, properties);
        this.seal = seal;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.townmarket910.town_emblem.hint"));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        var held = context.getItemInHand();
        if (player == null || !player.isShiftKeyDown()) {
            if (!level.isClientSide()) held.remove(DataComponents.CUSTOM_DATA);
            return super.useOn(context);
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        var clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        String dimension = level.dimension().identifier().toString();
        CompoundTag selection = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!selection.getStringOr("Dimension", "").equals(dimension)
                || selection.getIntOr("Face", -1) != face.get3DDataValue()) {
            selection.putString("Dimension", dimension);
            selection.putInt("Face", face.get3DDataValue());
            selection.putLong("Corner", clicked.asLong());
            CustomData.set(DataComponents.CUSTOM_DATA, held, selection);
            player.sendOverlayMessage(Component.translatable("item.townmarket910.town_emblem.start"));
            return InteractionResult.SUCCESS;
        }
        var rectangle = TownEmblemTile.fromCorners(BlockPos.of(selection.getLongOr("Corner", clicked.asLong())), clicked, face);
        if (rectangle == null) {
            held.remove(DataComponents.CUSTOM_DATA);
            player.sendOverlayMessage(Component.translatable("item.townmarket910.town_emblem.size", TownEmblemTile.MAX_SIZE));
            return InteractionResult.FAIL;
        }
        ArrayList<ItemStack> supplies = new ArrayList<>();
        supplies.add(held);
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack != held && stack.is(this)) supplies.add(stack);
        }
        int area = rectangle.width() * rectangle.height();
        if (!player.hasInfiniteMaterials() && supplies.stream().mapToInt(ItemStack::getCount).sum() < area) {
            player.sendOverlayMessage(Component.translatable("item.townmarket910.town_emblem.materials", area));
            return InteractionResult.FAIL;
        }
        var state = ((TownEmblemBlock) getBlock()).face(face, seal);
        for (int row = 0; row < rectangle.height(); row++) for (int column = 0; column < rectangle.width(); column++) {
            BlockPos pos = rectangle.target(column, row);
            BlockPos back = pos.relative(face.getOpposite());
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)
                    || !level.mayInteract(player, pos) || !level.mayInteract(player, back) || !player.mayUseItemAt(pos, face, held)
                    || !level.isEmptyBlock(pos) || !state.canSurvive(level, pos)) {
                player.sendOverlayMessage(Component.translatable("item.townmarket910.town_emblem.blocked"));
                return InteractionResult.FAIL;
            }
        }
        var placed = new ArrayList<BlockPos>();
        for (int row = 0; row < rectangle.height(); row++) for (int column = 0; column < rectangle.width(); column++) {
            BlockPos pos = rectangle.target(column, row);
            if (level.setBlock(pos, state, Block.UPDATE_CLIENTS)) placed.add(pos);
            if (placed.isEmpty() || !placed.getLast().equals(pos) || !(level.getBlockEntity(pos) instanceof TownEmblemBlockEntity tile)) {
                for (BlockPos other : placed) level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                player.sendOverlayMessage(Component.translatable("item.townmarket910.town_emblem.blocked"));
                return InteractionResult.FAIL;
            }
            tile.setTile(new TownEmblemTile(rectangle.width(), rectangle.height(), column, row));
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
        held.remove(DataComponents.CUSTOM_DATA);
        if (!player.hasInfiniteMaterials()) for (ItemStack stack : supplies) {
            int used = Math.min(area, stack.getCount());
            stack.shrink(used);
            area -= used;
            if (area == 0) break;
        }
        player.getInventory().setChanged();
        return InteractionResult.SUCCESS;
    }
}
