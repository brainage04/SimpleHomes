package io.github.brainage04.simplehomes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class HomeData extends SavedData {
    private static final Codec<Set<UUID>> GUESTS_CODEC =
            UUIDUtil.STRING_CODEC.listOf().xmap(HashSet::new, List::copyOf);
    private static final Codec<HomeData> CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Codec.unboundedMap(
                                                            UUIDUtil.STRING_CODEC,
                                                            byHomeName(HomeLocation.CODEC))
                                                    .optionalFieldOf("homes", Map.of())
                                                    .forGetter(data -> data.homes),
                                            Codec.unboundedMap(
                                                            UUIDUtil.STRING_CODEC,
                                                            byHomeName(GUESTS_CODEC))
                                                    .optionalFieldOf("shares", Map.of())
                                                    .forGetter(data -> data.shares))
                                    .apply(instance, HomeData::new));

    public static final SavedDataType<HomeData> TYPE =
            new SavedDataType<>(
                    SimpleHomes.of("homes"),
                    HomeData::new,
                    CODEC,
                    DataFixTypes.SAVED_DATA_MAP_DATA);

    private final Map<UUID, Map<String, HomeLocation>> homes;
    private final Map<UUID, Map<String, Set<UUID>>> shares;

    public HomeData() {
        this(Map.of(), Map.of());
    }

    private HomeData(
            final Map<UUID, Map<String, HomeLocation>> homes,
            final Map<UUID, Map<String, Set<UUID>>> shares) {
        this.homes = new HashMap<>(homes);
        this.shares = new HashMap<>();
        // SavedData can recover a partial homes map while decoding every share. A later
        // /sethome must not inherit permissions from a location that failed to load.
        shares.forEach(
                (owner, grants) -> {
                    final Map<String, HomeLocation> locations = homes.get(owner);
                    if (locations != null) {
                        grants.keySet().retainAll(locations.keySet());
                        if (!grants.isEmpty()) {
                            this.shares.put(owner, grants);
                        }
                    }
                });
    }

    private static <V> Codec<Map<String, V>> byHomeName(final Codec<V> value) {
        return Codec.unboundedMap(Codec.STRING, value).xmap(HashMap::new, Function.identity());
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
        final Map<String, Set<UUID>> ownerShares = this.shares.getOrDefault(owner, Map.of());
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

    public enum EnumSetResult {
        CREATED,
        UPDATED,
        LIMIT_REACHED
    }
}
