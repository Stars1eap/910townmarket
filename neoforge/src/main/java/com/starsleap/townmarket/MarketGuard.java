package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;

import java.util.List;

public final class MarketGuard extends PathfinderMob implements RangedAttackMob {
    public static final String GUARD_TAG = "townmarket910_guard";
    private static final String ROLE_KEY = "townmarket910_role";
    private static final String HOME_KEY = "townmarket910_home";
    private static final String PATROL_AXIS_KEY = "townmarket910_patrol_axis";
    private static final String PATROL_CURSOR_KEY = "townmarket910_patrol_cursor";
    private static final String PATROL_WAIT_KEY = "townmarket910_patrol_wait";

    public MarketGuard(EntityType<? extends MarketGuard> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketGuard.this) && super.canUse();
            }
        });
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.05, true) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketGuard.this)
                        && !isRangedRole()
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                BlockPos post = home();
                boolean patrol = role().contains("巡逻");
                return (patrol || distanceToSqr(
                        post.getX() + 0.5,
                        post.getY(),
                        post.getZ() + 0.5
                ) <= 18.0 * 18.0) && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(3, new RangedAttackGoal(this, 0.8, 35, 18.0F) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketGuard.this)
                        && isRangedRole()
                        && super.canUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketGuard.this) && super.canUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketGuard.this) && super.canUse();
            }
        });
        targetSelector.addGoal(
                1,
                new NearestAttackableTargetGoal<>(this, Monster.class, true) {
                    @Override
                    public boolean canUse() {
                        return NpcAiThrottle.shouldThink(MarketGuard.this)
                                && super.canUse();
                    }
                }
        );
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = getTarget();
        if (target != null) {
            return;
        }
        if (target == null) {
            Player player = level.getNearestPlayer(this, 12.0);
            if (player != null) {
                getLookControl().setLookAt(player, 30.0F, 30.0F);
            }
        }
        String role = role();
        BlockPos home = home();
        if (role.contains("巡逻")) {
            tickPatrol(role);
        } else if (!"哨塔".equals(role)
                && !"市场守卫".equals(role)
                && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 100.0
                && NpcAiThrottle.canRepath(this)) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.8);
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Arrow arrow = new Arrow(
                serverLevel,
                this,
                new ItemStack(Items.ARROW),
                new ItemStack(ModItems.GUARD_BOW.get())
        );
        double dx = target.getX() - getX();
        double dy = target.getEyeY() - arrow.getY();
        double dz = target.getZ() - getZ();
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.06, dz, 1.55F, 2.0F);
        arrow.setBaseDamage(8.0);
        arrow.setCritArrow(true);
        serverLevel.addFreshEntity(arrow);
    }

    static void configure(MarketGuard guard, String role) {
        guard.setCustomName(Component.literal("910 守卫 · " + role)
                .withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD));
        guard.setCustomNameVisible(true);
        guard.setPersistenceRequired();
        guard.setPermanentlyInvulnerable(true);
        guard.setNoAi(false);
        guard.getNavigation().setCanFloat(false);
        guard.getNavigation().setMaxVisitedNodesMultiplier(0.7F);
        guard.setSilent(true);
        guard.addTag(GUARD_TAG);
        guard.getPersistentData().putString(ROLE_KEY, role);
        guard.getPersistentData().putLong(HOME_KEY, guard.blockPosition().asLong());
        if ("城墙巡逻".equals(role)) {
            guard.getPersistentData().putString(
                    PATROL_AXIS_KEY,
                    detectWallAxis(guard)
            );
        }
        if (guard.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            guard.getAttribute(Attributes.ATTACK_DAMAGE)
                    .setBaseValue("哨塔".equals(role) ? 4.0 : 10.0);
        }
        if (guard.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
            guard.getAttribute(Attributes.MOVEMENT_SPEED)
                    .setBaseValue(role.contains("巡逻") ? 0.28 : 0.22);
        }
        guard.setItemSlot(
                EquipmentSlot.MAINHAND,
                new ItemStack("哨塔".equals(role)
                        ? ModItems.GUARD_BOW.get()
                        : ModItems.GUARD_BLADE.get())
        );
        guard.setItemSlot(
                EquipmentSlot.HEAD,
                new ItemStack("哨塔".equals(role) ? Items.CHAINMAIL_HELMET : Items.IRON_HELMET)
        );
        guard.setItemSlot(
                EquipmentSlot.CHEST,
                new ItemStack("哨塔".equals(role) ? Items.CHAINMAIL_CHESTPLATE : Items.IRON_CHESTPLATE)
        );
        guard.setItemSlot(
                EquipmentSlot.FEET,
                new ItemStack("哨塔".equals(role) ? Items.CHAINMAIL_BOOTS : Items.IRON_BOOTS)
        );
        if (!"哨塔".equals(role)) {
            guard.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            guard.setDropChance(slot, 0.0F);
        }
    }

    private boolean isRangedRole() {
        return "哨塔".equals(role());
    }

    private String role() {
        String stored = getPersistentData().getStringOr(ROLE_KEY, "");
        if (!stored.isBlank()) {
            return stored;
        }
        String name = getCustomName() == null ? "" : getCustomName().getString();
        int separator = name.lastIndexOf('·');
        return separator < 0 ? "入口岗" : name.substring(separator + 1).trim();
    }

    private BlockPos home() {
        if (!getPersistentData().contains(HOME_KEY)) {
            getPersistentData().putLong(HOME_KEY, blockPosition().asLong());
        }
        return BlockPos.of(getPersistentData().getLongOr(
                HOME_KEY,
                blockPosition().asLong()
        ));
    }

    private void tickPatrol(String role) {
        long now = level().getGameTime();
        long waitUntil = getPersistentData().getLongOr(PATROL_WAIT_KEY, 0L);
        if (now < waitUntil || getNavigation().isInProgress()) {
            return;
        }
        if (!isPatrolLeader()) {
            MarketGuard leader = findPatrolLeader(role);
            if (leader != null) {
                double distance = distanceToSqr(leader);
                if (distance > 2.25 && NpcAiThrottle.canRepath(this)) {
                    getNavigation().moveTo(leader, 0.72);
                }
                return;
            }
        }
        List<BlockPos> route = patrolRoute(role);
        int cursor = Math.floorMod(
                getPersistentData().getIntOr(PATROL_CURSOR_KEY, 0),
                route.size()
        );
        BlockPos target = route.get(cursor);
        double distance = distanceToSqr(
                target.getX() + 0.5,
                target.getY(),
                target.getZ() + 0.5
        );
        if (distance <= 4.0) {
            getPersistentData().putInt(
                    PATROL_CURSOR_KEY,
                    (cursor + 1) % route.size()
            );
            getPersistentData().putLong(
                    PATROL_WAIT_KEY,
                    now + 20L + Math.floorMod(getId(), 21)
            );
            return;
        }
        if ((getNavigation().isDone() || getNavigation().isStuck())
                && NpcAiThrottle.canRepath(this)) {
            if (getNavigation().isStuck()) {
                getNavigation().stop();
                getPersistentData().putLong(
                        PATROL_WAIT_KEY,
                        now + 40L + Math.floorMod(getId(), 21)
                );
            }
            getNavigation().moveTo(
                    target.getX() + 0.5,
                    target.getY(),
                    target.getZ() + 0.5,
                    role.contains("巡逻") ? 0.4 : 0.32
            );
        }
    }

    private List<BlockPos> patrolRoute(String role) {
        BlockPos home = home();
        if ("城墙巡逻".equals(role)) {
            String axis = getPersistentData().getStringOr(PATROL_AXIS_KEY, "x");
            if ("x".equals(axis)) {
                return List.of(
                        home.offset(-18, 0, 0),
                        home.offset(18, 0, 0),
                        home.offset(30, 0, 0),
                        home.offset(-30, 0, 0)
                );
            }
            return List.of(
                    home.offset(0, 0, -18),
                    home.offset(0, 0, 18),
                    home.offset(0, 0, 30),
                    home.offset(0, 0, -30)
            );
        }
        if ("主干道巡逻".equals(role)) {
            return List.of(
                    home.offset(0, 0, -16),
                    home.offset(0, 0, 16),
                    home.offset(8, 0, 0),
                    home.offset(-8, 0, 0)
            );
        }
        return List.of(
                home.offset(6, 0, 0),
                home.offset(0, 0, 6),
                home.offset(-6, 0, 0),
                home.offset(0, 0, -6)
        );
    }

    private boolean isPatrolLeader() {
        return Math.floorMod(home().asLong(), 3) == 0;
    }

    private MarketGuard findPatrolLeader(String role) {
        return level().getEntitiesOfClass(
                MarketGuard.class,
                getBoundingBox().inflate(24.0),
                candidate -> candidate != this
                        && role.equals(candidate.role())
                        && candidate.isPatrolLeader()
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    public static MarketGuard spawn(
            ServerLevel level,
            BlockPos pos,
            float yRot,
            String role
    ) {
        // One guard is intentionally spawned for every authored post. The
        // town has more than sixteen posts, so a broad-area population cap
        // would silently leave most of the walls and streets unmanned.
        MarketGuard existing = level.getEntitiesOfClass(
                MarketGuard.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1.0)
        ).stream().findFirst().orElse(null);
        if (existing != null) {
            configure(existing, role);
            return existing;
        }
        MarketGuard guard = ModEntities.MARKET_GUARD.get().spawn(
                level,
                pos,
                EntitySpawnReason.STRUCTURE
        );
        if (guard != null) {
            configure(guard, role);
            guard.setYRot(yRot);
            guard.setYHeadRot(yRot);
            guard.setYBodyRot(yRot);
        }
        return guard;
    }

    private static String detectWallAxis(MarketGuard guard) {
        int xBricks = 0;
        int zBricks = 0;
        for (int offset = 1; offset <= 4; offset++) {
            for (int y = -5; y <= -2; y++) {
                if (guard.level().getBlockState(guard.blockPosition().offset(offset, y, 0))
                        .is(Blocks.DEEPSLATE_BRICKS)) {
                    xBricks++;
                }
                if (guard.level().getBlockState(guard.blockPosition().offset(-offset, y, 0))
                        .is(Blocks.DEEPSLATE_BRICKS)) {
                    xBricks++;
                }
                if (guard.level().getBlockState(guard.blockPosition().offset(0, y, offset))
                        .is(Blocks.DEEPSLATE_BRICKS)) {
                    zBricks++;
                }
                if (guard.level().getBlockState(guard.blockPosition().offset(0, y, -offset))
                        .is(Blocks.DEEPSLATE_BRICKS)) {
                    zBricks++;
                }
            }
        }
        return xBricks >= zBricks ? "x" : "z";
    }
}
