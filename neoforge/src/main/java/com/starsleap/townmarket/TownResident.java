package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

public final class TownResident extends PathfinderMob {
    public static final int VARIANT_COUNT = 16;
    public static final String RESIDENT_TAG = ResidentDialogueMenu.RESIDENT_TAG;
    public static final String SPECIAL_TAG = "townmarket910_special_npc";
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(TownResident.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> NPC_TYPE =
            SynchedEntityData.defineId(TownResident.class, EntityDataSerializers.STRING);
    private static final String HOME_KEY = "townmarket910_resident_home";
    private static final String APPEARANCE_PREFIX = "townmarket910_appearance_";
    private static final String FAMILY_PREFIX = "townmarket910_family_";
    private static final String SERVICE_PREFIX = "townmarket910_population_special_";
    private static final int[] FAMILY_VARIANTS = {0, 5, 7, 4};
    private static final List<ServiceAppearance> SERVICE_APPEARANCES = List.of(
            new ServiceAppearance(2, "blacksmith"), new ServiceAppearance(5, "innkeeper"),
            new ServiceAppearance(4, "quartermaster"), new ServiceAppearance(3, "priest"),
            new ServiceAppearance(1, "captain"), new ServiceAppearance(9, "steward"),
            new ServiceAppearance(6, "baker"), new ServiceAppearance(10, "gardener"),
            new ServiceAppearance(12, "airship"), new ServiceAppearance(8, "clerk"),
            new ServiceAppearance(9, "guildmaster"), new ServiceAppearance(1, "fisher")
    );
    private static final int[] ADULT_SUIT_VARIANTS = {0, 1, 2, 8, 9, 10};
    private static final int[] ADULT_DRESS_VARIANTS = {4, 5, 12, 13};
    private static final int[] GIRL_VARIANTS = {7, 15};

    public TownResident(EntityType<? extends TownResident> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
        builder.define(NPC_TYPE, "resident");
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("TownAppearance", variant());
        output.putString("TownRole", npcType());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String roleFromSave = input.getStringOr("TownRole", "");
        if (!roleFromSave.isBlank()) {
            setNpcType(roleFromSave);
            setVariant(input.getIntOr("TownAppearance", 0));
            return;
        }
        // Town population tags are already persisted by Entity and loaded before this method.
        for (String tag : entityTags()) {
            if (tag.startsWith(SERVICE_PREFIX)) {
                int index = populationIndex(tag, SERVICE_PREFIX.length());
                if (index >= 0 && index < SERVICE_APPEARANCES.size()) {
                    ServiceAppearance appearance = SERVICE_APPEARANCES.get(index);
                    String role = appearance.role();
                    if ("airship".equals(role) && getName().getString().startsWith("城门值守 ·")) {
                        role = "gatekeeper";
                    }
                    setVariant(appearance.variant());
                    setNpcType(role);
                    return;
                }
            }
        }
        int appearance = -1;
        int legacyFamilyMember = -1;
        for (String tag : entityTags()) {
            if (tag.startsWith(APPEARANCE_PREFIX)) {
                appearance = populationIndex(tag, APPEARANCE_PREFIX.length());
            } else if (tag.startsWith(FAMILY_PREFIX)) {
                legacyFamilyMember = populationIndex(tag, tag.lastIndexOf('_') + 1);
            }
        }
        if (appearance >= 0 && appearance < VARIANT_COUNT) {
            setVariant(appearance);
        } else if (legacyFamilyMember >= 0 && legacyFamilyMember < FAMILY_VARIANTS.length) {
            setVariant(FAMILY_VARIANTS[legacyFamilyMember]);
        }
        if (entityTags().contains(SPECIAL_TAG)) {
            setNpcType("special_quest_giver");
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(TownResident.this) && super.canUse();
            }
        });
        goalSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true) {
            @Override
            public boolean canUse() { return ResidentSchedule.hasHome(TownResident.this) && super.canUse(); }
        });
        goalSelector.addGoal(4, new ResidentWanderGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(TownResident.this) && super.canUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(TownResident.this) && super.canUse();
            }
        });
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!getPersistentData().contains(HOME_KEY)) {
            getPersistentData().putLong(HOME_KEY, blockPosition().asLong());
        }
        BlockPos home = BlockPos.of(getPersistentData().getLongOr(
                HOME_KEY,
                blockPosition().asLong()
        ));
        if (entityTags().contains(SPECIAL_TAG)) {
            if (TownRoutines.tick(this, level, npcType(), home)) return;
            getNavigation().stop();
            Player nearby = level.getNearestPlayer(this, 10.0);
            if (nearby != null) {
                getLookControl().setLookAt(nearby, 30.0F, 30.0F);
            }
            return;
        }
        if (ResidentSchedule.tick(this, level) || MarketVisitorSchedule.tick(this, level)) return;
        double homeDistance = distanceToSqr(
                home.getX() + 0.5,
                home.getY(),
                home.getZ() + 0.5
        );
        boolean seekShelter = level.getSkyDarken() > 4 || level.isRainingAt(home);
        if ((homeDistance > 100.0 || (seekShelter && homeDistance > 16.0))
                && NpcAiThrottle.canRepath(this)) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.7);
        }
        Player player = level.getNearestPlayer(this, 8.0);
        if (player != null) {
            getLookControl().setLookAt(player, 25.0F, 25.0F);
            if (tickCount % 130 == 0) {
                swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            }
        }
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public int skinVariant() {
        if (!"resident".equals(npcType())) {
            return variant();
        }
        int[] choices = switch (variant()) {
            case 0 -> ADULT_SUIT_VARIANTS;
            case 5 -> ADULT_DRESS_VARIANTS;
            case 7 -> GIRL_VARIANTS;
            default -> null;
        };
        return choices == null ? variant() : choices[Math.floorMod(getUUID().hashCode(), choices.length)];
    }

    public String npcType() {
        return entityData.get(NPC_TYPE);
    }

    void setNpcType(String value) {
        entityData.set(NPC_TYPE, value == null || value.isBlank() ? "resident" : value);
    }

    private void setVariant(int variant) {
        entityData.set(VARIANT, Math.floorMod(variant, VARIANT_COUNT));
    }

    public static TownResident spawn(
            ServerLevel level,
            BlockPos pos,
            int variant,
            String name
    ) {
        TownResident resident = ModEntities.TOWN_RESIDENT.get().spawn(
                level,
                pos,
                EntitySpawnReason.STRUCTURE
        );
        if (resident == null) {
            return null;
        }
        resident.setVariant(variant);
        resident.setPersistenceRequired();
        resident.setPermanentlyInvulnerable(true);
        resident.getNavigation().setCanOpenDoors(true);
        resident.getNavigation().setCanFloat(false);
        resident.getNavigation().setMaxVisitedNodesMultiplier(0.8F);
        resident.setCustomName(Component.literal(name).withStyle(ChatFormatting.AQUA));
        resident.setCustomNameVisible(false);
        resident.addTag(RESIDENT_TAG);
        resident.addTag(APPEARANCE_PREFIX + (resident.variant() + 1));
        resident.setNpcType("resident");
        resident.getPersistentData().putLong(HOME_KEY, pos.asLong());
        if (resident.getAttribute(Attributes.MAX_HEALTH) != null) {
            resident.getAttribute(Attributes.MAX_HEALTH).setBaseValue(
                    variant == 3 || variant == 6 ? 16.0 : 20.0
            );
        }
        if (resident.getAttribute(Attributes.SCALE) != null) {
            double[] scales = {
                    1.03, 0.98, 1.05, 0.94, 0.96, 0.92, 0.93, 0.84,
                    1.04, 1.00, 0.99, 0.82, 0.95, 0.97, 0.92, 0.83
            };
            resident.getAttribute(Attributes.SCALE).setBaseValue(
                    scales[Math.floorMod(variant, VARIANT_COUNT)]
            );
        }
        resident.setHealth(resident.getMaxHealth());
        return resident;
    }

    public static boolean isFemaleVariant(int variant) {
        int value = Math.floorMod(variant, VARIANT_COUNT);
        return (value >= 4 && value <= 7) || value >= 12;
    }

    public static boolean isChildVariant(int variant) {
        int value = Math.floorMod(variant, VARIANT_COUNT);
        return value == 7 || value == 11 || value == 15;
    }

    public static boolean isElderVariant(int variant) {
        int value = Math.floorMod(variant, VARIANT_COUNT);
        return value == 3 || value == 6 || value == 14;
    }

    private static int populationIndex(String tag, int start) {
        try {
            return Integer.parseInt(tag, start, tag.length(), 10) - 1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private record ServiceAppearance(int variant, String role) {
    }

    public static TownResident spawnSpecial(
            ServerLevel level,
            BlockPos pos,
            int variant,
            String name
    ) {
        TownResident resident = spawn(level, pos, variant, name);
        if (resident != null) {
            resident.setCustomName(Component.literal(name)
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            resident.setCustomNameVisible(true);
            resident.addTag(SPECIAL_TAG);
            resident.setNpcType("special_quest_giver");
            resident.setYRot(180.0F);
            resident.setYHeadRot(180.0F);
            resident.setYBodyRot(180.0F);
            resident.getNavigation().setCanOpenDoors(false);
            if (resident.getAttribute(Attributes.SCALE) != null) {
                resident.getAttribute(Attributes.SCALE).setBaseValue(1.02);
            }
        }
        return resident;
    }
}
