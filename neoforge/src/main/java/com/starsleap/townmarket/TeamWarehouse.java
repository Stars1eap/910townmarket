package com.starsleap.townmarket;

import java.util.UUID;

/** Serialized without AE types so existing worlds can load after AE2 is removed. */
final class TeamWarehouse {
    static final String PRESERVES = "townmarket910:orchard_preserves";
    record Anchor(String dimension, long position, UUID marker) {
        String location() {
            var pos = net.minecraft.core.BlockPos.of(position);
            return dimension + " " + pos.getX() + "," + pos.getY() + "," + pos.getZ();
        }
        String receiptSource() { return "ae2/" + marker + " @ " + location(); }
    }
    record Grant(Anchor anchor, UUID revision, UUID grantedBy) {}
    record Deposit(UUID id, UUID actor, Anchor anchor, String item, int requested, int attempted, int applied) {}
    record View(Anchor anchor, String error, long available, long otherVariants, boolean craftable, UUID device, Object network) {
        boolean ready() { return anchor != null && error.isEmpty(); }
        String describe() {
            return ready() ? "终端 AE 仓 · " + anchor.location() + " · 精确组件键 " + available + " · 其他版本 " + otherVariants + (craftable ? " · 当网样板可制作（非库存）" : "")
                    : error;
        }
    }
}
