package com.starsleap.townmarket;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.npc.villager.Villager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = TownMarketMod.MOD_ID)
public final class TownVillagerAppearance {
    public static final ContextKey<Boolean> SEATED_VENDOR = new ContextKey<>(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "seated_vendor"));
    private static final String FARMER_TAG = "townmarket910_farmer";
    private static final String STALL_TAG = "townmarket910_stall_vendor";
    private static final AttachmentType<Integer> APPEARANCE = AttachmentType.builder(() -> 0)
            .sync(ByteBufCodecs.VAR_INT)
            .build();
    private static final int FARMER = 1;
    private static final int STALLHOLDER = 2;
    private static final int ALLEY_SELLER = 3;
    static final String ALLEY_TAG_PREFIX = "townmarket910_population_stall_alley_";
    private static final Identifier FARMER_TEXTURE = texture("market_farmer");
    private static final Identifier[] STALL_TEXTURES = {
            texture("stallholder_produce"), texture("stallholder_fish"),
            texture("stallholder_cloth"), texture("stallholder_tools")
    };

    private TownVillagerAppearance() {
    }

    @SubscribeEvent
    public static void registerAttachment(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
                Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "town_villager_appearance"), () -> APPEARANCE);
    }

    @SubscribeEvent
    public static void onLoaded(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel)
                || !(event.getEntity() instanceof Villager villager)) {
            return;
        }
        if (villager.entityTags().contains(FARMER_TAG)) {
            villager.setData(APPEARANCE, FARMER);
        } else if (villager.entityTags().contains(STALL_TAG)) {
            villager.setData(APPEARANCE, villager.entityTags().stream().anyMatch(tag -> tag.startsWith(ALLEY_TAG_PREFIX))
                ? ALLEY_SELLER : STALLHOLDER);
        }
    }

    static void dressFarmer(Villager villager) {
        villager.addTag(FARMER_TAG);
        villager.setData(APPEARANCE, FARMER);
    }

    static void dressStallholder(Villager villager) {
        villager.addTag(STALL_TAG);
        villager.setData(APPEARANCE, villager.entityTags().stream().anyMatch(tag -> tag.startsWith(ALLEY_TAG_PREFIX))
                ? ALLEY_SELLER : STALLHOLDER);
    }

    public static boolean isSeated(Villager villager) {
        return Integer.valueOf(ALLEY_SELLER).equals(villager.getExistingDataOrNull(APPEARANCE));
    }

    public static Identifier skin(Villager villager) {
        Integer appearance = villager.getExistingDataOrNull(APPEARANCE);
        if (appearance == null) {
            return null;
        }
        if (appearance == FARMER) {
            return FARMER_TEXTURE;
        }
        return villager.getVillagerData().profession().unwrapKey().map(key -> switch (key.identifier().getPath()) {
            case "farmer", "butcher" -> STALL_TEXTURES[0];
            case "fisherman" -> STALL_TEXTURES[1];
            case "shepherd", "leatherworker", "cartographer", "librarian" -> STALL_TEXTURES[2];
            default -> STALL_TEXTURES[3];
        }).orElse(STALL_TEXTURES[3]);
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "textures/entity/" + name + ".png");
    }
}
