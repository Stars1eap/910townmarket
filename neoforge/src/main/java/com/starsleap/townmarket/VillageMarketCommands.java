package com.starsleap.townmarket;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

public final class VillageMarketCommands {
    private VillageMarketCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> admin = dispatcher.getRoot()
                .getChild("910")
                .getChild("admin");
        if (admin == null) {
            return;
        }
        admin.addChild(Commands.literal("stall")
                .requires(VillageMarketCommands::isAdmin)
                .then(Commands.literal("list").executes(context -> list(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("nearest").executes(context -> nearest(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("tp-nearest").executes(context -> teleportNearest(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("tp")
                        .then(Commands.argument("index", IntegerArgumentType.integer(1, 999))
                                .executes(context -> teleport(
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "index")
                                ))))
                .build());
    }

    private static boolean isAdmin(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static int list(ServerPlayer player) {
        List<StallLocation> stalls = stalls(player);
        if (stalls.isEmpty()) {
            player.sendSystemMessage(Component.literal(
                    "尚未记录 910 黑市小摊。请先接近一个有村民的村庄触发摊位生成。"
            ).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        player.sendSystemMessage(Component.literal("已记录的 910 黑市小摊：")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (int index = 0; index < stalls.size(); index++) {
            StallLocation stall = stalls.get(index);
            player.sendSystemMessage(Component.literal(
                    "[" + (index + 1) + "] " + shortDimension(stall.dimension)
                            + " @ " + stall.pos.getX() + ", " + stall.pos.getY()
                            + ", " + stall.pos.getZ()
                            + " · " + (int) Math.sqrt(player.distanceToSqr(
                            stall.pos.getX() + 0.5,
                            stall.pos.getY(),
                            stall.pos.getZ() + 0.5
                    )) + " 格"
            ).withStyle(ChatFormatting.GRAY));
        }
        player.sendSystemMessage(Component.literal(
                "传送：/910 admin stall tp <编号> 或 /910 admin stall tp-nearest"
        ).withStyle(ChatFormatting.AQUA));
        return stalls.size();
    }

    private static int nearest(ServerPlayer player) {
        StallLocation stall = nearestLocation(player);
        if (stall == null) {
            player.sendSystemMessage(Component.literal("当前没有已记录的 910 黑市小摊。")
                    .withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        player.sendSystemMessage(Component.literal(
                "最近黑市：" + shortDimension(stall.dimension)
                        + " @ " + stall.pos.getX() + ", " + stall.pos.getY()
                        + ", " + stall.pos.getZ()
        ).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int teleportNearest(ServerPlayer player) {
        StallLocation stall = nearestLocation(player);
        if (stall == null) {
            player.sendSystemMessage(Component.literal("当前没有可传送的 910 黑市小摊。")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        return doTeleport(player, stall);
    }

    private static int teleport(ServerPlayer player, int index) {
        List<StallLocation> stalls = stalls(player);
        if (index < 1 || index > stalls.size()) {
            player.sendSystemMessage(Component.literal("黑市编号不存在。")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        return doTeleport(player, stalls.get(index - 1));
    }

    private static int doTeleport(ServerPlayer player, StallLocation stall) {
        Identifier dimensionId = Identifier.tryParse(stall.dimension);
        ServerLevel level = dimensionId == null
                ? null
                : player.level().getServer().getLevel(
                net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.DIMENSION,
                        dimensionId
                )
        );
        if (level == null) {
            player.sendSystemMessage(Component.literal("黑市所在维度当前不可用。")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        BlockPos target = stall.pos.offset(0, 1, -2);
        player.teleportTo(
                level,
                target.getX() + 0.5,
                target.getY(),
                target.getZ() + 0.5,
                Set.of(),
                player.getYRot(),
                player.getXRot(),
                true
        );
        player.sendSystemMessage(Component.literal(
                "已传送到 910 黑市小摊：" + stall.pos.getX() + ", "
                        + stall.pos.getY() + ", " + stall.pos.getZ()
        ).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static StallLocation nearestLocation(ServerPlayer player) {
        return stalls(player).stream()
                .filter(stall -> stall.dimension.equals(
                        player.level().dimension().identifier().toString()
                ))
                .min(Comparator.comparingDouble(stall -> player.distanceToSqr(
                        stall.pos.getX() + 0.5,
                        stall.pos.getY(),
                        stall.pos.getZ() + 0.5
                )))
                .orElse(null);
    }

    private static List<StallLocation> stalls(ServerPlayer player) {
        return TownMarketMod.teamStore().marketStalls.stream()
                .map(VillageMarketCommands::parse)
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator
                        .comparing((StallLocation stall) -> stall.dimension)
                        .thenComparingInt(stall -> stall.pos.getX())
                        .thenComparingInt(stall -> stall.pos.getZ()))
                .toList();
    }

    private static StallLocation parse(String value) {
        String[] parts = value.split("\\|");
        if (parts.length != 4) {
            return null;
        }
        try {
            return new StallLocation(
                    parts[0],
                    new BlockPos(
                            Integer.parseInt(parts[1]),
                            Integer.parseInt(parts[2]),
                            Integer.parseInt(parts[3])
                    )
            );
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String shortDimension(String dimension) {
        return dimension.contains(":")
                ? dimension.substring(dimension.indexOf(':') + 1)
                : dimension;
    }

    private record StallLocation(String dimension, BlockPos pos) {
    }
}
