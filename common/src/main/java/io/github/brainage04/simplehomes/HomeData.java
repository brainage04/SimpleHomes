package io.github.brainage04.simplehomes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class HomeData extends SavedData {
    private static final Codec<Map<String, HomeLocation>> OWNER_HOMES_CODEC =
            Codec.unboundedMap(Codec.STRING, HomeLocation.CODEC);
    private static final Codec<Map<String, List<UUID>>> OWNER_SHARES_CODEC =
            Codec.unboundedMap(Codec.STRING, UUIDUtil.STRING_CODEC.listOf());
    private static final Codec<HomeData> CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.unboundedMap(
                                                            UUIDUtil.STRING_CODEC,
                                                            OWNER_HOMES_CODEC)
                                                    .optionalFieldOf("homes", Map.of())
                                                    .forGetter(HomeData::homesSnapshot),
                                            Codec.unboundedMap(
                                                            UUIDUtil.STRING_CODEC,
                                                            OWNER_SHARES_CODEC)
                                                    .optionalFieldOf("shares", Map.of())
                                                    .forGetter(HomeData::sharesSnapshot))
                                    .apply(instance, HomeData::new));

    public static final SavedDataType<HomeData> TYPE =
            new SavedDataType<>(
                    SimpleHomes.of("homes"),
                    HomeData::new,
                    CODEC,
                    DataFixTypes.SAVED_DATA_MAP_DATA);

    private final Map<UUID, Map<String, HomeLocation>> homes = new HashMap<>();
    private final Map<UUID, Map<String, Set<UUID>>> shares = new HashMap<>();

    public HomeData() {}

    private HomeData(
            final Map<UUID, Map<String, HomeLocation>> homes,
            final Map<UUID, Map<String, List<UUID>>> shares) {
        homes.forEach((owner, entries) -> this.homes.put(owner, new HashMap<>(entries)));
        shares.forEach(
                (owner, entries) -> {
                    final Map<String, Set<UUID>> ownerShares = new HashMap<>();
                    entries.forEach((name, guests) -> ownerShares.put(name, new HashSet<>(guests)));
                    this.shares.put(owner, ownerShares);
                });
    }

    public static HomeData get(final MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public EnumSetResult setHome(
            final UUID owner,
            final String name,
            final HomeLocation location,
            final int maximumHomes) {
        final Map<String, HomeLocation> ownerHomes =
                this.homes.computeIfAbsent(owner, ignored -> new HashMap<>());
        final boolean exists = ownerHomes.containsKey(name);
        if (!exists && ownerHomes.size() >= maximumHomes) {
            return EnumSetResult.LIMIT_REACHED;
        }
        ownerHomes.put(name, location);
        this.setDirty();
        return exists ? EnumSetResult.UPDATED : EnumSetResult.CREATED;
    }

    public Optional<HomeLocation> getHome(final UUID owner, final String name) {
        return Optional.ofNullable(this.homes.getOrDefault(owner, Map.of()).get(name));
    }

    public List<String> homeNames(final UUID owner) {
        return this.homes.getOrDefault(owner, Map.of()).keySet().stream().sorted().toList();
    }

    public boolean allows(final UUID owner, final String name, final UUID guest) {
        return owner.equals(guest)
                || this.shares
                        .getOrDefault(owner, Map.of())
                        .getOrDefault(name, Set.of())
                        .contains(guest);
    }

    /** The owners whose home {@code name} {@code guest} may use, {@code guest} included. */
    public List<UUID> ownersAllowing(final String name, final UUID guest) {
        return this.homes.entrySet().stream()
                .filter(entry -> entry.getValue().containsKey(name))
                .map(Map.Entry::getKey)
                .filter(owner -> this.allows(owner, name, guest))
                .toList();
    }

    public List<UUID> guests(final UUID owner, final String name) {
        return List.copyOf(this.shares.getOrDefault(owner, Map.of()).getOrDefault(name, Set.of()));
    }

    public int grant(final UUID owner, final String name, final Collection<UUID> guests) {
        if (this.getHome(owner, name).isEmpty()) {
            return -1;
        }
        final Set<UUID> allowed =
                this.shares
                        .computeIfAbsent(owner, ignored -> new HashMap<>())
                        .computeIfAbsent(name, ignored -> new HashSet<>());
        final int before = allowed.size();
        guests.stream().filter(guest -> !owner.equals(guest)).forEach(allowed::add);
        final int changed = allowed.size() - before;
        if (changed > 0) {
            this.setDirty();
        }
        return changed;
    }

    public int revoke(final UUID owner, final String name, final Collection<UUID> guests) {
        if (this.getHome(owner, name).isEmpty()) {
            return -1;
        }
        final Map<String, Set<UUID>> ownerShares = this.shares.get(owner);
        if (ownerShares == null) {
            return 0;
        }
        final Set<UUID> allowed = ownerShares.get(name);
        if (allowed == null) {
            return 0;
        }
        final int before = allowed.size();
        allowed.removeAll(guests);
        final int changed = before - allowed.size();
        if (allowed.isEmpty()) {
            ownerShares.remove(name);
        }
        if (ownerShares.isEmpty()) {
            this.shares.remove(owner);
        }
        if (changed > 0) {
            this.setDirty();
        }
        return changed;
    }

    private Map<UUID, Map<String, HomeLocation>> homesSnapshot() {
        final Map<UUID, Map<String, HomeLocation>> copy = new HashMap<>();
        this.homes.forEach((owner, entries) -> copy.put(owner, Map.copyOf(entries)));
        return Map.copyOf(copy);
    }

    private Map<UUID, Map<String, List<UUID>>> sharesSnapshot() {
        final Map<UUID, Map<String, List<UUID>>> copy = new HashMap<>();
        this.shares.forEach(
                (owner, entries) -> {
                    final Map<String, List<UUID>> ownerShares = new HashMap<>();
                    entries.forEach(
                            (name, guests) -> ownerShares.put(name, new ArrayList<>(guests)));
                    copy.put(owner, Map.copyOf(ownerShares));
                });
        return Map.copyOf(copy);
    }

    public enum EnumSetResult {
        CREATED,
        UPDATED,
        LIMIT_REACHED
    }
}
