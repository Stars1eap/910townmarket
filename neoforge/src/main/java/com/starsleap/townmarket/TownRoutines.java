package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

import static com.starsleap.townmarket.TownChapterRules.*;

/** Short, local schedules for named NPCs. No teleporting, chunk tickets or duplicate workers. */
final class TownRoutines {
    private TownRoutines() {}

    static boolean tick(Mob npc, ServerLevel level, String role, BlockPos home) {
        Map<String, BlockPos> posts = TownNpcLoader.currentPosts(level);
        BlockPos desk = posts.get(role);
        if (desk == null || desk.distSqr(home) > 36) return false;
        Project project = role.equals(Project.BRIDGE.speaker) ? Project.BRIDGE
                : role.equals(Project.LAMPS.speaker) ? Project.LAMPS : null;
        TownWorksPlot plot = project == null ? null : TownWorksPlot.find(posts, project);
        BlockPos work = posts.get("routine:" + role + ":work");
        BlockPos rest = posts.get("routine:" + role + ":rest");
        if (work == null && rest == null && plot == null) return false;
        if (npc.tickCount % 10 != 0) return true;

        if (!(level.getNearestPlayer(npc, 22.0) instanceof ServerPlayer observer)) return true;
        for (ServerPlayer visitor : level.players()) {
            boolean talking = visitor.containerMenu instanceof ResidentDialogueMenu menu && menu.talkingTo(npc)
                    || npc instanceof MarketVendor && visitor.containerMenu instanceof VendorDialogueMenu vendor && vendor.talkingToPrincipal();
            if (talking && visitor.distanceToSqr(npc) <= 64) {
                npc.getNavigation().stop();
                npc.getLookControl().setLookAt(visitor, 30, 30);
                return true;
            }
        }

        int hour = Math.floorMod(level.getOverworldClockTime(), 24_000);
        Phase phase = plot == null ? Phase.OPEN : TownChapter.works(level, project).phase();
        if (plot != null && phase == Phase.DONE) {
            for (ServerPlayer visitor : level.players()) {
                if (visitor.distanceToSqr(npc) <= 49 && npc.hasLineOfSight(visitor) && TownChapter.thank(visitor, project)) {
                    npc.getNavigation().stop();
                    npc.getLookControl().setLookAt(visitor, 30, 30);
                    return true;
                }
            }
        }
        Activity activity = activity(role, phase, hour);
        if (activity == Activity.REST) activity = Activity.DESK;
        BlockPos to = switch (activity) {
            case DESK -> home;
            case WORK -> plot == null ? work : plot.workSpot();
            case CHECK -> plot == null ? work : plot.secondWorkSpot();
            case REST -> plot == null ? rest : plot.restSpot();
        };
        if (to == null || !walkable(level, to)) to = home;
        if (npc.distanceToSqr(Vec3.atBottomCenterOf(to)) > 1.25) {
            if (walkable(level, to) && NpcAiThrottle.canRepath(npc)) {
                var path = npc.getNavigation().createPath(to, 0);
                if (path != null && path.canReach()) npc.getNavigation().moveTo(path, 0.68);
            }
            return true;
        }
        boolean working = activity == Activity.WORK || activity == Activity.CHECK;
        if (!(npc instanceof MarketVendor)) dressForWork(npc, working ? tool(role) : null);
        if (working && npc.tickCount % 40 == 0) {
            BlockPos focus = plot == null ? to.relative(npc.getDirection())
                    : activity == Activity.CHECK || project == Project.LAMPS ? to.relative(plot.inward()) : plot.at(0, 0, 5);
            npc.getLookControl().setLookAt(focus.getX() + .5, focus.getY() + .55, focus.getZ() + .5, 25, 30);
            npc.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        } else if (!working && observer.distanceToSqr(npc) <= 64) {
            npc.getLookControl().setLookAt(observer, 25, 25);
        }
        return true;
    }

    enum Activity { DESK, WORK, CHECK, REST }

    static Activity activity(String role, Phase phase, int hour) {
        return switch (role) {
            case "bridgekeeper", "lamplighter" -> switch (phase) {
                case FUNDED -> hour >= 1000 && hour < 11000 ? Activity.WORK : Activity.DESK;
                case BUILDING -> hour >= 6000 && hour < 12000 ? Activity.CHECK : Activity.WORK;
                case DONE -> hour >= 3500 && hour < 8500 ? Activity.CHECK : hour >= 12500 ? Activity.REST : Activity.DESK;
                case OPEN -> hour >= 13000 && hour < 22000 ? Activity.REST : Activity.DESK;
            };
            case "innkeeper" -> hour >= 2500 && hour < 8000 ? Activity.WORK : hour >= 19500 ? Activity.REST : Activity.DESK;
            case "baker" -> hour < 4500 ? Activity.WORK : hour >= 13600 ? Activity.REST : Activity.DESK;
            case "blacksmith" -> hour >= 4500 && hour < 10000 ? Activity.WORK : hour >= 15500 ? Activity.REST : Activity.DESK;
            case "gardener" -> hour < 4800 || hour >= 10500 && hour < 13000 ? Activity.WORK : hour >= 13500 ? Activity.REST : Activity.DESK;
            case "quartermaster" -> hour >= 8000 && hour < 11500 ? Activity.WORK : hour >= 16000 ? Activity.REST : Activity.DESK;
            case "captain" -> hour >= 12500 && hour < 20000 ? Activity.WORK : Activity.DESK;
            case "vendor" -> hour >= 9000 && hour < 12000 ? Activity.WORK : hour >= 19500 ? Activity.REST : Activity.DESK;
            case "fisher" -> hour < 4500 ? Activity.WORK : hour >= 14000 ? Activity.REST : Activity.DESK;
            default -> Activity.DESK;
        };
    }

    private static Item tool(String role) {
        return switch (role) {
            case "bridgekeeper" -> Items.WOODEN_AXE;
            case "lamplighter" -> Items.LANTERN;
            case "blacksmith" -> Items.IRON_NUGGET;
            case "baker" -> Items.BREAD;
            case "innkeeper" -> Items.BOWL;
            case "gardener" -> Items.BONE_MEAL;
            case "quartermaster", "captain" -> Items.PAPER;
            case "fisher" -> Items.FISHING_ROD;
            default -> null;
        };
    }

    private static void dressForWork(Mob npc, Item item) {
        if (item == null ? npc.getMainHandItem().isEmpty() : npc.getMainHandItem().is(item)) return;
        npc.setItemSlot(EquipmentSlot.MAINHAND, item == null ? ItemStack.EMPTY : new ItemStack(item));
        npc.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    private static boolean walkable(ServerLevel level, BlockPos pos) {
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false;
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.below()).isEmpty();
    }
}
