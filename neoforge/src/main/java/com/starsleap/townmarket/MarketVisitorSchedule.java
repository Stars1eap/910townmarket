package com.starsleap.townmarket;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/** A visitor approaches a counter, looks at the goods, then walks away carrying a purchase prop. */
final class MarketVisitorSchedule {
    private static final String PREFIX = "townmarket910_population_market_visitor_";

    static boolean isVisitor(TownResident resident) {
        return resident.level() instanceof ServerLevel level && resident.entityTags().stream().anyMatch(t -> t.startsWith(PREFIX))
                && TownNpcLoader.currentPosts(level).containsKey("market_counter:0");
    }

    private MarketVisitorSchedule() {}

    static boolean tick(TownResident resident, ServerLevel level) {
        if (!isVisitor(resident)) return false;
        if (Math.floorMod(resident.tickCount + resident.getId(), 10) != 0) return true;
        String tag = resident.entityTags().stream().filter(t -> t.startsWith(PREFIX)).findFirst().orElse(null);
        if (tag == null) return false;
        int index;
        try { index = Integer.parseInt(tag.substring(PREFIX.length())) - 1; }
        catch (NumberFormatException ignored) { return false; }
        var posts = TownNpcLoader.currentPosts(level);
        var entry = posts.get("market_visitor:" + index);
        var counter = posts.get("market_counter:" + index);
        if (entry == null || counter == null) return false;
        for (var player : level.players()) {
            if (player.distanceToSqr(resident) < 64 && player.containerMenu instanceof ResidentDialogueMenu menu
                    && menu.talkingTo(resident)) {
                resident.getNavigation().stop();
                resident.getLookControl().setLookAt(player, 25, 25);
                return true;
            }
        }
        int phase = Math.floorMod(level.getGameTime() + index * 137L, 1200);
        boolean shopping = phase < 600;
        boolean there = ResidentSchedule.move(resident, level, shopping ? counter : entry, 0.68);
        if (there && shopping) {
            resident.getLookControl().setLookAt(Vec3.atCenterOf(counter.relative(entry.getZ() < counter.getZ()
                    ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.SOUTH)));
            if (phase >= 500 && resident.getMainHandItem().isEmpty()) {
                // Visual activity only: must not take player stock or consume villager offers.
                resident.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BREAD));
                resident.setDropChance(EquipmentSlot.MAINHAND, 0);
                resident.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            }
        } else if (!shopping && phase >= 1000 && !resident.getMainHandItem().isEmpty()) {
            resident.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        return true;
    }
}
