package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Set;

public final class MarketGuard extends PathfinderMob implements RangedAttackMob {
    public static final String GUARD_TAG = "townmarket910_guard";
    private static final String ROLE_KEY = "townmarket910_role";
    private static final String HOME_KEY = "townmarket910_home";
    private static final String PATROL_AXIS_KEY = "townmarket910_patrol_axis";
    private static final String PATROL_CURSOR_KEY = "townmarket910_patrol_cursor";
    private static final String PATROL_WAIT_KEY = "townmarket910_patrol_wait";
    private static final String POPULATION_TAG_PREFIX = "townmarket910_population_";
    private static final String CITY_PATROL_TAG_PREFIX = POPULATION_TAG_PREFIX + "city_patrol_";
    private static final String LEGACY_MEMBER_TAG = "_member_";
    private static final int PATROL_DECISION_INTERVAL = 12;
    static final String GATE_REGISTRAR = "城门登记门卫";
    static final String REGISTRAR = "边境登记官";
    static final String CAPTAIN_SUFFIX = "队长";
    static final String BOW_SUFFIX = "弓手";
    private static final double BASE_MELEE_DAMAGE = 1.0;
    private static final double CAPTAIN_DAMAGE_BONUS = 4.0;
    private int returnStartTick = -1;
    private int nextReturnPathTick;
    private int nextPatrolDecisionTick;
    private static final String ROUTE_KEY = "townmarket910_route";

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
                        && !holdsGuardBow()
                        && super.canUse();
            }

            private int nextStrike;

            @Override
            protected void checkAndPerformAttack(LivingEntity target) {
                if (MarketGuard.this.tickCount >= nextStrike && canPerformAttack(target)) {
                    MarketGuard.this.swingForAttack(InteractionHand.MAIN_HAND);
                    MarketGuard.this.doHurtTarget(getServerLevel(MarketGuard.this), target);
                    nextStrike = MarketGuard.this.tickCount + 10;
                }
            }

            @Override
            public boolean canContinueToUse() {
                BlockPos post = home();
                boolean patrol = role().contains("巡逻");
                return (!onPlannedWallRoute() && patrol || distanceToSqr(
                        post.getX() + 0.5,
                        post.getY(),
                        post.getZ() + 0.5
                ) <= 18.0 * 18.0) && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(3, new Goal() {
            private int cooldown;
            private int drawTicks;

            {
                setFlags(java.util.EnumSet.of(Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                return holdsGuardBow() && getTarget() != null && getTarget().isAlive();
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void stop() {
                if (isUsingItem()) stopUsingItem();
                drawTicks = 0;
            }

            @Override
            public void tick() {
                LivingEntity enemy = getTarget();
                if (enemy == null) {
                    return;
                }
                getLookControl().setLookAt(enemy, 30.0F, 30.0F);
                cooldown = Math.max(0, cooldown - 1);
                double range = rangedDistance();
                if (distanceToSqr(enemy) > range * range || !getSensing().hasLineOfSight(enemy)) {
                    stop();
                    return;
                }
                if (cooldown > 0) return;
                if (!isUsingItem()) {
                    startUsingItem(InteractionHand.MAIN_HAND);
                    drawTicks = 0;
                } else if (++drawTicks >= 20) {
                    stop();
                    performRangedAttack(enemy, 1.0F);
                    cooldown = 25;
                }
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
                new NearestAttackableTargetGoal<>(this, LivingEntity.class, true,
                        (candidate, serverLevel) -> isThreat(serverLevel, candidate)) {
                    @Override
                    protected double getFollowDistance() {
                        return holdsGuardBow() ? rangedDistance() : super.getFollowDistance();
                    }

                    @Override
                    public boolean canUse() {
                        return NpcAiThrottle.shouldThink(MarketGuard.this) && super.canUse();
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
        if ((tickCount + getId()) % 20 == 0 && isInWall()) {
            BlockPos safe = nearbyPatrolGround(level, blockPosition(), 4);
            if (safe == null) safe = nearbyPatrolGround(level, home(), 4);
            if (safe != null) {
                getNavigation().stop();
                teleportTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
            }
            return;
        }
        var weapon = guardWeapon();
        if (!getMainHandItem().is(weapon) || !getMainHandItem().isEnchanted()) {
            setItemSlot(EquipmentSlot.MAINHAND, weapon.getDefaultInstance());
        }
        if (holdsGuardBow() && getOffhandItem().is(Items.SHIELD)) {
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        LivingEntity target = getTarget();
        boolean hostile = target != null && isThreat(level, target);
        Component label = guardName(TownCharacters.guardName(this), hostile && target instanceof ServerPlayer);
        if (!label.equals(getCustomName())) setCustomName(label);
        if (isStationaryArcher() || onPlannedWallRoute() && target != null) {
            getNavigation().stop();
        }
        if (hostile) {
            returnStartTick = -1;
            return;
        }
        if (target != null) setTarget(null);
        if (isRegistrar() && !GATE_REGISTRAR.equals(role()) && approachVisitor(level)) return;
        Player player = level.getNearestPlayer(this, 12.0);
        if (player != null) {
            getLookControl().setLookAt(player, 30.0F, 30.0F);
        }
        String role = role();
        if (role.contains("巡逻")) {
            if (onPlannedWallRoute() && distanceFromRouteSqr() > 36) returnToPost(level);
            else tickPatrol(role);
        } else {
            returnToPost(level);
        }
    }

    private double distanceFromRouteSqr() {
        return patrolRoute(role()).stream().mapToDouble(pos -> distanceToSqr(
                pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)).min().orElse(0);
    }

    private boolean isThreat(ServerLevel level, LivingEntity target) {
        if (!target.isAlive()) return false;
        return target instanceof Enemy || target instanceof ServerPlayer player && TownDefense.isHostile(level, this, player);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!(target instanceof LivingEntity living) || !isThreat(level, living)) return false;
        if (getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(meleeDamage());
        }
        return super.doHurtTarget(level, target);
    }

    private void returnToPost(ServerLevel level) {
        BlockPos post = home();
        double x = post.getX() + 0.5;
        double z = post.getZ() + 0.5;
        if (distanceToSqr(x, post.getY(), z) <= 0.8 && !isInWall()) {
            returnStartTick = -1;
            return;
        }
        if (level.getChunkSource().getChunkNow(post.getX() >> 4, post.getZ() >> 4) == null) return;
        if (returnStartTick < 0) returnStartTick = tickCount;
        if (isStationaryArcher() || tickCount - returnStartTick >= 100 || getNavigation().isStuck()) {
            BlockPos destination = nearbyPatrolGround(level, post, isStationaryArcher() ? 1 : 3);
            if (destination != null) {
                getNavigation().stop();
                teleportTo(destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5);
                returnStartTick = -1;
            }
        } else if (tickCount >= nextReturnPathTick && !getNavigation().isInProgress()) {
            nextReturnPathTick = tickCount + 20;
            getNavigation().moveTo(x, post.getY(), z, 0.95);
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
                getMainHandItem()
        );
        double dx = target.getX() - getX();
        arrow.addTag("townmarket910_guard_arrow");
        arrow.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
        double dy = target.getY(0.5) - arrow.getY();
        double dz = target.getZ() - getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double flightTicks = distance / 3.0;
        arrow.shoot(dx, dy + 0.026 * flightTicks * flightTicks, dz, 3.0F, 0.7F);
        arrow.setCritArrow(true);
        if (serverLevel.addFreshEntity(arrow)) {
            playSound(net.minecraft.sounds.SoundEvents.ARROW_SHOOT, 0.7F, 1.0F);
        }
    }

    private static Component guardName(String role, boolean hostile) {
        return Component.literal("910 守卫 · " + role)
                .withStyle(hostile ? ChatFormatting.RED : ChatFormatting.DARK_GREEN, ChatFormatting.BOLD);
    }

    boolean isRegistrar() {
        return GATE_REGISTRAR.equals(role()) || REGISTRAR.equals(role()) || "边境关卡".equals(role())
                && (entityTags().contains("townmarket910_population_checkpoint_north_-1")
                || entityTags().contains("townmarket910_population_checkpoint_south_1"));
    }

    private boolean approachVisitor(ServerLevel level) {
        long[] route = getPersistentData().getLongArray(ROUTE_KEY).orElseGet(() -> new long[0]);
        BlockPos landing = route.length == 0 ? home() : BlockPos.of(route[route.length - 1]);
        ServerPlayer visitor = null;
        double nearest = 18 * 18;
        for (ServerPlayer player : level.players()) {
            double distance = player.distanceToSqr(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
            if (distance < nearest && player.isAlive() && !player.isSpectator() && !TownVisits.registered(player)) {
                nearest = distance;
                visitor = player;
            }
        }
        if (visitor == null) return false;
        if (distanceToSqr(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5) > 2) {
            if (NpcAiThrottle.canRepath(this)) {
                getNavigation().moveTo(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5, 0.85);
            }
        } else {
            getLookControl().setLookAt(visitor, 30, 30);
            if (distanceToSqr(visitor) <= 64 && getSensing().hasLineOfSight(visitor) && visitor.containerMenu == visitor.inventoryMenu
                    && !TownVisits.profile(visitor).knows("registrar")) {
                TownVisits.openRegistration(visitor, this);
            }
        }
        return true;
    }

    static void configure(MarketGuard guard, String role) {
        guard.setCustomName(guardName(role, false));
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
                    .setBaseValue(guard.meleeDamage());
        }
        if (guard.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
            guard.getAttribute(Attributes.MOVEMENT_SPEED)
                    .setBaseValue(role.contains("巡逻") ? 0.28 : 0.22);
        }
        guard.setItemSlot(
                EquipmentSlot.MAINHAND,
                guard.guardWeapon().getDefaultInstance()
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
        guard.setItemSlot(EquipmentSlot.OFFHAND, guard.holdsGuardBow() ? ItemStack.EMPTY : new ItemStack(Items.SHIELD));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            guard.setDropChance(slot, 0.0F);
        }
    }

    private boolean isStationaryArcher() {
        return "哨塔".equals(role());
    }

    public boolean holdsGuardBow() {
        return isStationaryArcher() || "城墙巡逻".equals(role()) || role().endsWith(BOW_SUFFIX);
    }

    private boolean isCaptain() {
        return role().endsWith(CAPTAIN_SUFFIX);
    }

    private double meleeDamage() {
        return BASE_MELEE_DAMAGE + (isCaptain() ? CAPTAIN_DAMAGE_BONUS : 0.0);
    }

    private net.minecraft.world.item.Item guardWeapon() {
        return holdsGuardBow() ? ModItems.GUARD_BOW.get()
                : isCaptain() ? ModItems.CAPTAIN_BLADE.get() : ModItems.GUARD_BLADE.get();
    }

    private double rangedDistance() {
        return isStationaryArcher() || onPlannedWallRoute() ? 56.0 : 36.0;
    }

    public int skinVariant() {
        return Math.floorMod(getUUID().hashCode(), 4);
    }

    String role() {
        String stored = getPersistentData().getStringOr(ROLE_KEY, "");
        if (!stored.isBlank()) {
            return stored;
        }
        String name = getCustomName() == null ? "" : getCustomName().getString();
        int separator = name.lastIndexOf('·');
        return separator < 0 ? "入口岗" : name.substring(separator + 1).trim();
    }

    BlockPos home() {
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
        if (now < waitUntil || getNavigation().isInProgress() || tickCount < nextPatrolDecisionTick) {
            return;
        }
        nextPatrolDecisionTick = tickCount + PATROL_DECISION_INTERVAL;
        boolean repathGranted = false;
        PatrolFollower follower = patrolFollower(role, entityTags());
        if (follower != null && level() instanceof ServerLevel server) {
            MarketGuard captain = server.getEntitiesOfClass(MarketGuard.class, getBoundingBox().inflate(26.0),
                    guard -> guard.isAlive() && follower.matchesCaptain(guard.role(), guard.entityTags()))
                    .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (captain != null) {
                int slot = follower.slot();
                Direction forward = captain.getDirection();
                BlockPos requested = captain.blockPosition().relative(forward.getOpposite(), (slot + 1) / 2)
                        .relative(forward.getClockWise(), slot % 2 == 1 ? 1 : -1);
                BlockPos destination = nearbyPatrolGround(server, requested, 2);
                if (destination != null) {
                    if (distanceToSqr(destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5) <= 3.0) return;
                    if (!NpcAiThrottle.canRepath(this)) return;
                    repathGranted = true;
                    var path = getNavigation().createPath(destination, 0);
                    if (path != null && path.canReach() && getNavigation().moveTo(path, 0.78)) return;
                    // Reuse this decision's pathing allowance on the member's own route.
                }
            }
        }
        if (!getPersistentData().contains(ROUTE_KEY) && !isPatrolLeader()) {
            MarketGuard leader = findPatrolLeader(role);
            if (leader != null) {
                double distance = distanceToSqr(leader);
                if (distance > 2.25 && (repathGranted || NpcAiThrottle.canRepath(this))) {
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
        BlockPos requested = route.get(cursor);
        boolean authored = getPersistentData().contains(ROUTE_KEY);
        BlockPos target = requested;
        if (authored && level() instanceof ServerLevel server) {
            if (onPlannedWallRoute()) {
                target = server.getChunkSource().getChunkNow(requested.getX() >> 4, requested.getZ() >> 4) != null
                        && TownMarketTownBuilder.hasSpawnRoom(server, requested) ? requested : null;
            } else {
                target = nearbyPatrolGround(server, requested, 3);
            }
        }
        if (target == null) {
            getPersistentData().putInt(PATROL_CURSOR_KEY, (cursor + 1) % route.size());
            getPersistentData().putLong(PATROL_WAIT_KEY, now + 40L);
            return;
        }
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
                && (repathGranted || NpcAiThrottle.canRepath(this))) {
            if (!getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 0.65)) {
                getNavigation().stop();
                getPersistentData().putInt(PATROL_CURSOR_KEY, (cursor + 1) % route.size());
                getPersistentData().putLong(
                        PATROL_WAIT_KEY,
                        now + 40L + Math.floorMod(getId(), 21)
                );
            }
        }
    }

    private boolean onPlannedWallRoute() {
        return "城墙巡逻".equals(role()) && getPersistentData().contains(ROUTE_KEY);
    }

    void setRoute(List<BlockPos> route) {
        getPersistentData().putLongArray(ROUTE_KEY, route.stream().mapToLong(BlockPos::asLong).toArray());
    }

    private List<BlockPos> patrolRoute(String role) {
        long[] saved = getPersistentData().getLongArray(ROUTE_KEY).orElseGet(() -> new long[0]);
        if (saved.length > 0) {
            return java.util.Arrays.stream(saved).mapToObj(BlockPos::of).toList();
        }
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

    static PatrolFollower patrolFollower(String role, Set<String> tags) {
        if (!role.endsWith("近卫") && !role.endsWith(BOW_SUFFIX)) return null;
        String captainRole = role.substring(0, role.length() - 2) + CAPTAIN_SUFFIX;
        for (String tag : tags) {
            if (!tag.startsWith(POPULATION_TAG_PREFIX)) continue;
            int digitIndex = tag.length() - 1;
            int slot = tag.charAt(digitIndex) - '0';
            int legacySuffix = digitIndex - LEGACY_MEMBER_TAG.length();
            if (legacySuffix > POPULATION_TAG_PREFIX.length() && tag.startsWith(LEGACY_MEMBER_TAG, legacySuffix)
                    && slot >= 1 && slot <= 4) {
                return new PatrolFollower(captainRole, tag.substring(0, legacySuffix), slot);
            }
            if (tag.startsWith(CITY_PATROL_TAG_PREFIX) && digitIndex > CITY_PATROL_TAG_PREFIX.length()
                    && tag.charAt(digitIndex - 1) == '_' && slot >= 1 && slot <= 2) {
                return new PatrolFollower(captainRole, tag.substring(0, digitIndex) + "0", slot);
            }
        }
        return null;
    }

    record PatrolFollower(String captainRole, String captainTag, int slot) {
        boolean matchesCaptain(String role, Set<String> tags) {
            return captainRole.equals(role) && tags.contains(captainTag);
        }
    }

    private static BlockPos nearbyPatrolGround(ServerLevel level, BlockPos target, int radius) {
        for (int ring = 0; ring <= radius; ring++) {
            for (int dz = -ring; dz <= ring; dz++) for (int dx = -ring; dx <= ring; dx++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                BlockPos column = target.offset(dx, 0, dz);
                if (level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) == null) continue;
                for (int dy : new int[]{0, -1, 1, -2, 2}) {
                    BlockPos candidate = column.offset(0, dy, 0);
                    if (TownMarketTownBuilder.hasSpawnRoom(level, candidate)) return candidate;
                }
            }
        }
        return null;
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
        if (!TownMarketTownBuilder.hasSpawnRoom(level, pos)) return null;
        MarketGuard guard = ModEntities.MARKET_GUARD.get().spawn(
                level,
                pos,
                EntitySpawnReason.STRUCTURE
        );
        if (guard != null) {
            // EntityType.spawn can shift the position when aligning to the floor.
            var center = new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            guard.setPos(center.x, center.y, center.z);
            if (level.getBlockCollisions(guard, guard.getBoundingBox()).iterator().hasNext()) {
                guard.discard();
                return null;
            }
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
