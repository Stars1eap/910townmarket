package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class TeamStore {
    public static final String DEFAULT_TEAM_ID = "default";
    public static final int MAX_TEAM_MEMBERS = 6;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public long revision = 1L;
    public int progressionVersion = 0;
    private Map<UUID, MarketState> soloStoryMarkets = new HashMap<>();
    Map<String, Long> storySettlements = new LinkedHashMap<>();
    private Map<String, TeamWarehouse.Grant> warehouseGrants = new HashMap<>();
    TeamWarehouse.Grant warehouseGrant(String team) {
        return warehouseGrants == null ? null : warehouseGrants.get(team);
    }
    boolean setWarehouseGrant(Path file, UUID actor, TeamWarehouse.Grant grant) {
        if (!hasTeam(actor)) return false;
        var team = teamFor(actor);
        if (file == null || !team.canManage(actor.toString())) return false;
        if (warehouseGrants == null) warehouseGrants = new HashMap<>();
        var old = warehouseGrant(team.id);
        if (grant == null) warehouseGrants.remove(team.id);
        else warehouseGrants.put(team.id, grant);
        long oldRevision = revision;
        if (save(file)) return true;
        revision = oldRevision;
        if (old == null) warehouseGrants.remove(team.id);
        else warehouseGrants.put(team.id, old);
        return false;
    }
    Map<UUID, TeamWarehouse.Deposit> pendingAeDeposits = new HashMap<>();
    Map<UUID, TeamWarehouse.Deposit> lastAeDeposits = new HashMap<>();
    public Map<String, MarketState> teams = new LinkedHashMap<>();
    public Map<String, String> playerTeams = new HashMap<>();
    public Map<String, String> pendingInvites = new HashMap<>();
    public Set<String> globalUnlockedChannels = new LinkedHashSet<>();
    Set<String> procurementSuspensions = new LinkedHashSet<>();
    private AjiuStock ajiuStock = new AjiuStock();
    private Map<String, TownVisitProfile> townVisitors = new HashMap<>();
    public Set<String> authorizedPlayers = new LinkedHashSet<>();
    public Map<String, String> authorizedTeams = new HashMap<>();
    public Set<String> guideDeliveredPlayers = new LinkedHashSet<>();
    public Map<String, Double> vendorContributions = new LinkedHashMap<>();
    public Map<String, Long> guardGiftDays = new LinkedHashMap<>();
    public Map<String, Long> npcServiceDays = new LinkedHashMap<>();
    public Map<String, String> dialogueNodes = new LinkedHashMap<>();
    public Set<String> vendorRewardedPlayers = new LinkedHashSet<>();
    public Set<String> marketStalls = new LinkedHashSet<>();
    public Set<String> marketVillages = new LinkedHashSet<>();
    public Set<String> occupiedVillageCells = new LinkedHashSet<>();

    public static TeamStore load(Path file) {
        if (Files.isRegularFile(file)) {
            try {
                TeamStore store = GSON.fromJson(Files.readString(file), TeamStore.class);
                if (store != null) {
                    store.ensureLoaded();
                    return store;
                }
            } catch (Exception exception) {
                TownMarketMod.LOGGER.error("Failed to load team market data from {}", file, exception);
                preserveCorruptFile(file);
            }
            TeamStore backup = loadBackup(file);
            if (backup != null) {
                TownMarketMod.LOGGER.warn("Recovered team market data from {}", backupFile(file));
                backup.ensureLoaded();
                return backup;
            }
        }

        TeamStore store = new TeamStore();
        MarketState legacy = new MarketState();
        legacy.id = DEFAULT_TEAM_ID;
        legacy.name = "默认小镇";
        legacy.founder = "";
        legacy.createdAt = System.currentTimeMillis();
        for (String crafter : legacy.marketCrafters) {
            legacy.memberRoles.putIfAbsent(crafter, MarketState.MEMBER);
            store.playerTeams.put(crafter, DEFAULT_TEAM_ID);
        }
        store.teams.put(DEFAULT_TEAM_ID, legacy);
        store.ensureLoaded();
        return store;
    }

    TownVisitProfile visitor(UUID player) {
        if (townVisitors == null) townVisitors = new HashMap<>();
        return townVisitors.computeIfAbsent(player.toString(), id -> new TownVisitProfile());
    }

    AjiuStock ajiuStock() {
        if (ajiuStock == null) {
            ajiuStock = new AjiuStock();
        }
        return ajiuStock;
    }

    MarketState storyMarket(String account) {
        if (account.startsWith("team:")) return teams.get(account.substring(5));
        if (!account.startsWith("solo:")) return null;
        UUID actor;
        try { actor = UUID.fromString(account.substring(5)); }
        catch (IllegalArgumentException e) { return null; }
        if (soloStoryMarkets == null) soloStoryMarkets = new HashMap<>();
        return soloStoryMarkets.computeIfAbsent(actor, id -> {
            var market = new MarketState();
            market.id = account;
            market.name = "个人夜市";
            market.setBalanceCents(0);
            return market;
        });
    }

    boolean creditStory(Path file, ServerStoryLedger.Receipt receipt, boolean procurementEnabled, long marketDay) {
        if (file == null || receipt.cents() <= 0 || !(receipt.account().startsWith("team:") || receipt.repeating() && receipt.account().equals("solo:" + receipt.actor()))) return false;
        if (storySettlements == null) storySettlements = new LinkedHashMap<>();
        String key = receipt.id().toString();
        Long prior = storySettlements.get(key);
        if (prior != null) return prior == receipt.cents();
        MarketState market = storyMarket(receipt.account());
        if (market == null || receipt.cents() > market.balanceRoomCents()) return false;

        long previousBalance = market.balanceCents();
        long previousRevision = revision;
        Map<MarketState.PriceData, Long> previousSales = new LinkedHashMap<>();
        if (receipt.marketDay() != null && receipt.marketDay() == marketDay) {
            receipt.goods().forEach((id, count) -> {
                var price = market.tradePrice(id, procurementEnabled);
                previousSales.put(price, price.soldToday);
                market.recordSale(id, count, procurementEnabled);
            });
        }
        market.setBalanceCents(previousBalance + receipt.cents());
        storySettlements.put(key, receipt.cents());
        if (save(file)) return true;
        storySettlements.remove(key);
        market.setBalanceCents(previousBalance);
        previousSales.forEach((price, count) -> price.soldToday = count);
        revision = previousRevision;
        return false;
    }

    private Map<UUID, String> aeRecoveryAudit = new LinkedHashMap<>();
    boolean reconcileDeposit(Path file, UUID id, int observed, String operator, String evidence) {
        if (file == null || evidence.isBlank()) return false;
        var intent = pendingAeDeposits.values().stream().filter(d -> d.id().equals(id)).findFirst().orElse(null);
        if (intent == null || observed < 0 || observed > intent.attempted()
                || intent.applied() >= 0 && intent.applied() != observed) return false;
        if (aeRecoveryAudit == null) aeRecoveryAudit = new LinkedHashMap<>();
        var audited = new TeamWarehouse.Deposit(id, intent.actor(), intent.anchor(), intent.item(), intent.requested(), intent.attempted(), observed);
        long prevRevision = revision;
        pendingAeDeposits.remove(intent.actor());
        var previous = lastAeDeposits.put(intent.actor(), audited);
        aeRecoveryAudit.put(id, operator + " · actor " + intent.actor() + " · " + intent.anchor().location()
                + " · " + intent.item() + " · confirmed " + observed + " · " + evidence);
        if (save(file)) return true;
        revision = prevRevision;
        aeRecoveryAudit.remove(id);
        pendingAeDeposits.put(intent.actor(), intent);
        if (previous == null) lastAeDeposits.remove(intent.actor()); else lastAeDeposits.put(intent.actor(), previous);
        return false;
    }

    public boolean save(Path file) {
        if (file == null) {
            TownMarketMod.LOGGER.error("Cannot save 910 team data before a server world is loaded");
            return false;
        }
        try {
            revision++;
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(this), StandardCharsets.UTF_8);
            try {
                Files.move(
                        temporary,
                        file,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.copy(file, backupFile(file), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException backupException) {
                TownMarketMod.LOGGER.warn(
                        "Could not refresh team market backup {}",
                        backupFile(file),
                        backupException
                );
            }
            return true;
        } catch (IOException exception) {
            TownMarketMod.LOGGER.error("Failed to save team market data to {}", file, exception);
            return false;
        }
    }

    public boolean isAuthorized(UUID playerId) {
        ensureLoaded();
        String key = playerId.toString();
        String teamId = playerTeams.get(key);
        if (teamId == null) {
            MarketState recovered = teamFor(playerId);
            teamId = recovered == null ? DEFAULT_TEAM_ID : recovered.id;
        }
        return authorizedPlayers.contains(key)
                && Objects.equals(authorizedTeams.get(key), teamId);
    }

    public void authorize(UUID playerId) {
        ensureLoaded();
        String key = playerId.toString();
        MarketState team = teamFor(playerId);
        authorizedPlayers.add(key);
        authorizedTeams.put(key, team == null ? DEFAULT_TEAM_ID : team.id);
    }

    public void revokeAuthorization(UUID playerId) {
        ensureLoaded();
        String key = playerId.toString();
        authorizedPlayers.remove(key);
        authorizedTeams.remove(key);
    }

    public MarketState defaultTeam() {
        ensureLoaded();
        return teams.get(DEFAULT_TEAM_ID);
    }

    public MarketState teamFor(UUID playerId) {
        ensureLoaded();
        String key = playerId.toString();
        String teamId = playerTeams.get(key);
        MarketState team = teams.get(teamId);
        if (team == null) {
            team = recoverMembership(key);
            if (team != null) {
                return team;
            }
            return defaultTeam();
        }
        return team;
    }

    public boolean hasTeam(UUID playerId) {
        ensureLoaded();
        MarketState team = teamFor(playerId);
        return team != null && !DEFAULT_TEAM_ID.equals(team.id);
    }

    public MarketState teamForId(String playerId) {
        try {
            return teamFor(UUID.fromString(playerId));
        } catch (IllegalArgumentException exception) {
            return defaultTeam();
        }
    }

    public MarketState findTeam(String reference) {
        MarketState byId = teams.get(reference);
        if (byId != null) {
            return byId;
        }
        for (MarketState team : teams.values()) {
            if (team.name.equalsIgnoreCase(reference)) {
                return team;
            }
        }
        return null;
    }

    public boolean nameExists(String name, String exceptTeamId) {
        for (MarketState team : teams.values()) {
            if (!team.id.equals(exceptTeamId) && team.name.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    boolean finishGateRegistration(Path file, UUID player, String playerName, TownVisitProfile.Identity identity, String name) {
        if (file == null) return false;
        var existing = teamFor(player);
        boolean creating = DEFAULT_TEAM_ID.equals(existing.id);
        if (creating && (!TeamCommands.validTeamName(name) || nameExists(name, null))) return false;
        var profile = visitor(player);
        if (!profile.registerAtGate(identity)) return false;
        String key = player.toString();
        String oldTeam = playerTeams.get(key);
        String invite = pendingInvites.get(key);
        String authorization = authorizedTeams.get(key);
        boolean wasAuthorized = authorizedPlayers.contains(key);
        Double contribution = vendorContributions.get(key);
        String oldRole = existing.memberRoles.get(key);
        String oldName = existing.memberNames.get(key);
        var craftGrants = teams.values().stream().filter(team -> team.marketCrafters.contains(key)).toList();
        MarketState created = creating ? createTeam(player, name) : null;
        if (created != null) created.memberNames.put(key, playerName);
        long oldRevision = revision;
        if (save(file)) return true;
        revision = oldRevision;
        profile.undoGateRegistration();
        if (created != null) {
            teams.remove(created.id);
            restoreEntry(playerTeams, key, oldTeam);
            restoreEntry(pendingInvites, key, invite);
            restoreEntry(authorizedTeams, key, authorization);
            if (!wasAuthorized) authorizedPlayers.remove(key);
            else authorizedPlayers.add(key);
            restoreEntry(vendorContributions, key, contribution);
            restoreEntry(existing.memberRoles, key, oldRole);
            restoreEntry(existing.memberNames, key, oldName);
            craftGrants.forEach(team -> team.marketCrafters.add(key));
        }
        return false;
    }

    private static <T> void restoreEntry(Map<String, T> map, String key, T value) {
        if (value == null) map.remove(key);
        else map.put(key, value);
    }

    public MarketState createTeam(UUID founderId, String name) {
        String playerId = founderId.toString();
        TransferState transfer = captureTransferState(playerId);
        leaveCurrentTeam(founderId);
        String teamId = UUID.randomUUID().toString();
        MarketState team = new MarketState();
        team.id = teamId;
        team.name = name;
        team.founder = founderId.toString();
        team.createdAt = System.currentTimeMillis();
        team.memberRoles.put(founderId.toString(), MarketState.FOUNDER);
        teams.put(teamId, team);
        playerTeams.put(playerId, teamId);
        pendingInvites.remove(founderId.toString());
        applyGlobalChannels(team);
        restoreTransferState(playerId, team, transfer);
        return team;
    }

    public boolean joinTeam(UUID playerId, MarketState team) {
        ensureLoaded();
        String key = playerId.toString();
        if (!team.isMember(key)
                && team.memberRoles.size() >= MAX_TEAM_MEMBERS) {
            return false;
        }
        TransferState transfer = captureTransferState(key);
        leaveCurrentTeam(playerId);
        playerTeams.put(key, team.id);
        team.memberRoles.put(key, MarketState.MEMBER);
        pendingInvites.remove(key);
        restoreTransferState(key, team, transfer);
        return true;
    }

    public void leaveCurrentTeam(UUID playerId) {
        String key = playerId.toString();
        String oldId = playerTeams.get(key);
        MarketState old = teams.get(oldId);
        if (old != null) {
            old.memberRoles.remove(key);
            old.memberNames.remove(key);
        }
        playerTeams.remove(key);
        resetTeamBoundPlayerState(key);
    }

    public void clearTeamBoundPlayerState(UUID playerId) {
        ensureLoaded();
        resetTeamBoundPlayerState(playerId.toString());
    }

    private void resetTeamBoundPlayerState(String playerId) {
        authorizedPlayers.remove(playerId);
        authorizedTeams.remove(playerId);
        vendorContributions.remove(playerId);
        for (MarketState team : teams.values()) {
            team.marketCrafters.remove(playerId);
        }
    }

    private TransferState captureTransferState(String playerId) {
        return new TransferState(
                authorizedPlayers.contains(playerId),
                vendorContributions.getOrDefault(playerId, 0.0)
        );
    }

    private void restoreTransferState(
            String playerId,
            MarketState team,
            TransferState transfer
    ) {
        if (transfer.authorized()) {
            authorizedPlayers.add(playerId);
            authorizedTeams.put(playerId, team.id);
            team.marketCrafters.add(playerId);
        }
        if (transfer.contribution() > 0.0) {
            vendorContributions.put(playerId, transfer.contribution());
        }
    }

    public void assignDefault(UUID playerId) {
        MarketState team = teamFor(playerId);
        team.memberRoles.putIfAbsent(playerId.toString(), MarketState.MEMBER);
    }

    public List<MarketState> sortedTeams() {
        List<MarketState> result = new ArrayList<>(teams.values());
        result.sort(Comparator.comparing(team -> team.name.toLowerCase(Locale.ROOT)));
        return result;
    }

    public int onlineTeamMembers(MarketState team, Iterable<? extends net.minecraft.server.level.ServerPlayer> players) {
        int count = 0;
        for (var player : players) {
            if (team.isMember(player.getUUID().toString())) {
                count++;
            }
        }
        return count;
    }

    private void ensureLoaded() {
        if (pendingAeDeposits == null) pendingAeDeposits = new HashMap<>();
        if (lastAeDeposits == null) lastAeDeposits = new HashMap<>();
        if (teams == null) {
            teams = new LinkedHashMap<>();
        }
        teams.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        if (playerTeams == null) {
            playerTeams = new HashMap<>();
        }
        if (pendingInvites == null) {
            pendingInvites = new HashMap<>();
        } else {
            pendingInvites.entrySet().removeIf(entry ->
                    entry.getKey() == null
                            || entry.getValue() == null
                            || entry.getValue().isBlank()
            );
        }
        if (globalUnlockedChannels == null) {
            globalUnlockedChannels = new LinkedHashSet<>();
        }
        if (procurementSuspensions == null) {
            procurementSuspensions = new LinkedHashSet<>();
        }
        if (authorizedPlayers == null) {
            authorizedPlayers = new LinkedHashSet<>();
        }
        authorizedPlayers.removeIf(value -> value == null || value.isBlank());
        if (authorizedTeams == null) {
            authorizedTeams = new HashMap<>();
        }
        authorizedTeams.entrySet().removeIf(
                entry -> entry.getKey() == null || entry.getValue() == null
        );
        if (guideDeliveredPlayers == null) {
            guideDeliveredPlayers = new LinkedHashSet<>();
        }
        guideDeliveredPlayers.removeIf(value -> value == null || value.isBlank());
        if (vendorContributions == null) {
            vendorContributions = new LinkedHashMap<>();
        } else {
            vendorContributions.entrySet().removeIf(
                    entry -> entry.getKey() == null || entry.getValue() == null
            );
        }
        if (vendorRewardedPlayers == null) {
            vendorRewardedPlayers = new LinkedHashSet<>();
        }
        vendorRewardedPlayers.removeIf(value -> value == null || value.isBlank());
        if (dialogueNodes == null) {
            dialogueNodes = new LinkedHashMap<>();
        } else {
            dialogueNodes.entrySet().removeIf(
                    entry -> entry.getKey() == null || entry.getValue() == null
            );
        }
        if (guardGiftDays == null) {
            guardGiftDays = new LinkedHashMap<>();
        } else {
            guardGiftDays.entrySet().removeIf(
                    entry -> entry.getKey() == null || entry.getValue() == null
            );
        }
        if (npcServiceDays == null) {
            npcServiceDays = new LinkedHashMap<>();
        } else {
            npcServiceDays.entrySet().removeIf(
                    entry -> entry.getKey() == null || entry.getValue() == null
            );
        }
        if (marketStalls == null) {
            marketStalls = new LinkedHashSet<>();
        }
        marketStalls.removeIf(value -> value == null || value.isBlank());
        if (marketVillages == null) {
            marketVillages = new LinkedHashSet<>();
        }
        if (occupiedVillageCells == null) {
            occupiedVillageCells = new LinkedHashSet<>();
        }
        marketVillages.removeIf(value -> value == null || value.isBlank());
        occupiedVillageCells.removeIf(value -> value == null || value.isBlank());
        authorizedPlayers.removeIf(value -> value == null || value.isBlank());
        MarketState defaults = teams.get(DEFAULT_TEAM_ID);
        if (defaults == null) {
            defaults = new MarketState();
            defaults.id = DEFAULT_TEAM_ID;
            defaults.name = "默认小镇";
            defaults.createdAt = System.currentTimeMillis();
            teams.put(DEFAULT_TEAM_ID, defaults);
        }
        if (progressionVersion < 2) {
            // Version 2 makes automatic progression strictly sequential and
            // removes obsolete tool/technology stages from older saves.
            for (MarketState team : teams.values()) {
                if (team.unlockedChannels == null) {
                    team.unlockedChannels = new LinkedHashSet<>();
                }
                team.unlockedChannels.retainAll(Set.of("basic"));
            }
            progressionVersion = 2;
        }
        for (MarketState team : teams.values()) {
            team.ensureLoadedFields();
            authorizedPlayers.addAll(team.marketCrafters);
            if (team.id == null || team.id.isBlank()) {
                team.id = UUID.randomUUID().toString();
            }
            if (team.name == null || team.name.isBlank()) {
                team.name = team.id;
            }
            if (team.memberRoles == null) {
                team.memberRoles = new LinkedHashMap<>();
            }
            if (team.memberNames == null) {
                team.memberNames = new LinkedHashMap<>();
            }
            applyGlobalChannels(team);
        }
        rebuildPlayerTeamIndex();
        for (String playerId : authorizedPlayers) {
            authorizedTeams.putIfAbsent(
                    playerId,
                    playerTeams.getOrDefault(playerId, DEFAULT_TEAM_ID)
            );
        }
    }

    private void rebuildPlayerTeamIndex() {
        for (Map.Entry<String, String> entry : new ArrayList<>(playerTeams.entrySet())) {
            MarketState mapped = teams.get(entry.getValue());
            if (mapped == null || !mapped.isMember(entry.getKey())) {
                playerTeams.remove(entry.getKey());
            }
        }
        for (MarketState team : teams.values()) {
            if (DEFAULT_TEAM_ID.equals(team.id)) {
                continue;
            }
            for (String playerId : team.memberRoles.keySet()) {
                String current = playerTeams.get(playerId);
                if (current == null || DEFAULT_TEAM_ID.equals(current)) {
                    recoverMembership(playerId);
                }
            }
        }
        MarketState defaults = teams.get(DEFAULT_TEAM_ID);
        if (defaults != null) {
            for (String playerId : defaults.memberRoles.keySet()) {
                playerTeams.putIfAbsent(playerId, DEFAULT_TEAM_ID);
            }
        }
    }

    private MarketState recoverMembership(String playerId) {
        MarketState found = null;
        for (MarketState team : teams.values()) {
            if (!team.isMember(playerId)) {
                continue;
            }
            if (playerId.equals(team.founder)) {
                found = team;
                break;
            }
            if (found == null || team.createdAt > found.createdAt) {
                found = team;
            }
        }
        if (found != null) {
            playerTeams.put(playerId, found.id);
        }
        return found;
    }

    private record TransferState(boolean authorized, double contribution) {
    }

    public void applyGlobalChannels(MarketState team) {
        if (team == null) {
            return;
        }
        if (team.unlockedChannels == null) {
            team.unlockedChannels = new LinkedHashSet<>();
        }
        team.unlockedChannels.add("basic");
        if (globalUnlockedChannels != null) {
            team.unlockedChannels.addAll(globalUnlockedChannels);
        }
    }

    private static TeamStore loadBackup(Path file) {
        Path backup = backupFile(file);
        if (!Files.isRegularFile(backup)) {
            return null;
        }
        try {
            return GSON.fromJson(Files.readString(backup), TeamStore.class);
        } catch (Exception exception) {
            TownMarketMod.LOGGER.error("Failed to load team market backup {}", backup, exception);
            return null;
        }
    }

    private static void preserveCorruptFile(Path file) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        Path copy = file.resolveSibling(
                file.getFileName() + ".corrupt-" + System.currentTimeMillis()
        );
        try {
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
            TownMarketMod.LOGGER.warn("Preserved unreadable team market data at {}", copy);
        } catch (IOException copyException) {
            TownMarketMod.LOGGER.error("Failed to preserve corrupt team market data {}", file, copyException);
        }
    }

    private static Path backupFile(Path file) {
        return file.resolveSibling(file.getFileName() + ".bak");
    }
}
