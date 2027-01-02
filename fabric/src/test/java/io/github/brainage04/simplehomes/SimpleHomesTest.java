package io.github.brainage04.simplehomes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SimpleHomesTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void enforcesTheLimitButAllowsExistingHomesToBeUpdated() {
        final HomeData data = new HomeData();
        final UUID owner = UUID.randomUUID();
        final HomeLocation first = location(1);
        final HomeLocation updated = location(2);
        assertEquals(HomeData.EnumSetResult.CREATED, data.setHome(owner, "base", first, 1));
        assertEquals(HomeData.EnumSetResult.LIMIT_REACHED, data.setHome(owner, "mine", updated, 1));
        assertEquals(HomeData.EnumSetResult.UPDATED, data.setHome(owner, "base", updated, 1));
        assertEquals(updated, data.getHome(owner, "base").orElseThrow());
    }

    @Test
    void scopesSharedAccessToAnOwnerAndHome() {
        final HomeData data = new HomeData();
        final UUID owner = UUID.randomUUID();
        final UUID otherOwner = UUID.randomUUID();
        final UUID guest = UUID.randomUUID();
        data.setHome(owner, "base", location(1), 10);
        data.setHome(owner, "mine", location(2), 10);
        assertEquals(1, data.grant(owner, "base", List.of(guest)));
        assertTrue(data.allows(owner, "base", guest));
        assertFalse(data.allows(owner, "mine", guest));
        assertFalse(data.allows(otherOwner, "base", guest));
        assertEquals(1, data.revoke(owner, "base", List.of(guest)));
        assertFalse(data.allows(owner, "base", guest));
        assertEquals(-1, data.revoke(owner, "missing", List.of(guest)));
    }

    @Test
    void loadsTheConfigurableMaximumAndWritesTheDefault(@TempDir final Path directory)
            throws IOException {
        try {
            SimpleHomesConfig.load(directory);
            assertEquals(10, SimpleHomesConfig.maximumHomes());
            assertTrue(
                    Files.readString(directory.resolve("simplehomes.json"))
                            .contains("\"maximum_homes\": 10"));
            Files.writeString(directory.resolve("simplehomes.json"), "{\"maximum_homes\":3}");
            SimpleHomesConfig.load(directory);
            assertEquals(3, SimpleHomesConfig.maximumHomes());
        } finally {
            SimpleHomesConfig.load(directory.resolve("reset"));
        }
    }

    @Test
    void existingConfigsResetFallsUnlessExplicitlyDisabled(@TempDir final Path directory)
            throws IOException {
        final Path config = directory.resolve("simplehomes.json");
        try {
            SimpleHomesConfig.load(directory);
            assertTrue(SimpleHomesConfig.resetFall());
            final String previous = "{\n  \"maximum_homes\": 7\n}" + System.lineSeparator();
            Files.writeString(config, previous);
            SimpleHomesConfig.load(directory);
            assertEquals(7, SimpleHomesConfig.maximumHomes());
            assertTrue(SimpleHomesConfig.resetFall());
            assertEquals(previous, Files.readString(config));
            Files.writeString(config, "{\"maximum_homes\":7,\"reset_fall\":false}");
            SimpleHomesConfig.load(directory);
            assertFalse(SimpleHomesConfig.resetFall());
            assertEquals(7, SimpleHomesConfig.maximumHomes());
        } finally {
            SimpleHomesConfig.load(directory.resolve("reset"));
        }
    }

    @Test
    void invalidConfigurationFallsBackWithoutOverwritingTheFile(@TempDir final Path directory)
            throws IOException {
        final Path config = directory.resolve("simplehomes.json");
        try {
            for (String json :
                    List.of(
                            "{",
                            "null",
                            "[]",
                            "{}",
                            "{\"maximum_homes\":0}",
                            "{\"maximum_homes\":-1}",
                            "{\"maximum_homes\":3,\"reset_fall\":\"false\"}",
                            "{\"maximum_homes\":\"3\"}",
                            "{\"maximum_homes\":true}",
                            "{\"maximum_homes\":\"bad\"}")) {
                Files.writeString(config, "{\"maximum_homes\":3}");
                SimpleHomesConfig.load(directory);
                Files.writeString(config, json);
                SimpleHomesConfig.load(directory);
                assertEquals(10, SimpleHomesConfig.maximumHomes(), json);
                assertEquals(json, Files.readString(config));
            }
        } finally {
            SimpleHomesConfig.load(directory.resolve("reset"));
        }
    }

    @Test
    void fractionalAndOverflowingLimitsUseTheDefault(@TempDir final Path directory)
            throws IOException {
        try {
            for (String number : List.of("1.5", "4294967297", "2147483648", "1e100")) {
                Files.writeString(
                        directory.resolve("simplehomes.json"),
                        "{\"maximum_homes\":" + number + "}");
                SimpleHomesConfig.load(directory);
                assertEquals(10, SimpleHomesConfig.maximumHomes(), number);
            }
        } finally {
            SimpleHomesConfig.load(directory.resolve("reset"));
        }
    }

    @Test
    void homesAndPerHomeSharesSurviveSerialization() {
        final HomeData data = new HomeData();
        final UUID owner = new UUID(0, 1);
        final UUID otherOwner = new UUID(0, 2);
        final UUID guest = new UUID(0, 3);
        final HomeLocation base =
                new HomeLocation(
                        Identifier.withDefaultNamespace("the_nether"),
                        new Vec3(-12.25D, 64.0D, 32.75D),
                        75.0F,
                        -20.0F);
        data.setHome(owner, "base", base, 10);
        data.setHome(owner, "mine", location(2), 10);
        data.setHome(otherOwner, "base", location(3), 10);
        data.grant(owner, "base", List.of(guest));

        final HomeData restored = roundTrip(data);
        assertEquals(base, restored.getHome(owner, "base").orElseThrow());
        assertEquals(location(3), restored.getHome(otherOwner, "base").orElseThrow());
        assertEquals(List.of("base", "mine"), restored.homeNames(owner));
        assertTrue(restored.allows(owner, "base", guest));
        assertFalse(restored.allows(owner, "mine", guest));
        assertFalse(restored.allows(otherOwner, "base", guest));
        assertEquals(
                HomeData.EnumSetResult.UPDATED, restored.setHome(owner, "base", location(4), 1));
        assertTrue(restored.allows(owner, "base", guest));
        assertEquals(1, restored.revoke(owner, "base", List.of(guest)));
        assertFalse(roundTrip(restored).allows(owner, "base", guest));
    }

    @Test
    void sharingCountsOnlyNewGuestsAndMarksOnlyChangesDirty() {
        final HomeData data = new HomeData();
        final UUID owner = new UUID(0, 1);
        final UUID guest = new UUID(0, 2);
        assertEquals(-1, data.grant(owner, "missing", List.of(guest)));
        data.setHome(owner, "base", location(1), 1);
        data.setDirty(false);
        assertEquals(1, data.grant(owner, "base", List.of(owner, guest, guest)));
        assertTrue(data.isDirty());
        data.setDirty(false);
        assertEquals(0, data.grant(owner, "base", List.of(owner, guest)));
        assertFalse(data.isDirty());
        assertEquals(1, data.revoke(owner, "base", List.of(guest, guest)));
        assertTrue(data.isDirty());
        data.setDirty(false);
        assertEquals(0, data.revoke(owner, "base", List.of(guest)));
        assertFalse(data.isDirty());
        assertTrue(data.allows(owner, "base", owner));
    }

    @Test
    void aMalformedUuidDropsOnlyItsOwnEntry() {
        final String valid = "00000000-0000-0000-0000-000000000001";
        final String guest = "00000000-0000-0000-0000-000000000002";
        final String home = "{\"dimension\": \"minecraft:overworld\", \"position\": [1, 2, 3]}";
        final var json =
                JsonParser.parseString(
                        "{\"homes\": {\""
                                + valid
                                + "\": {\"base\": "
                                + home
                                + "}, \"not-a-uuid\": {\"base\": "
                                + home
                                + "}}, \"shares\": {\""
                                + valid
                                + "\": {\"base\": [\""
                                + guest
                                + "\", \"not-a-uuid\"]}}}");
        final var result = HomeData.TYPE.codec().parse(JsonOps.INSTANCE, json);
        assertTrue(result.error().isPresent());
        // The server loads the partial result (SavedDataStorage.java:93-95).
        final HomeData data = result.resultOrPartial(error -> {}).orElseThrow();
        assertTrue(data.getHome(UUID.fromString(valid), "base").isPresent());
        assertTrue(data.allows(UUID.fromString(valid), "base", UUID.fromString(guest)));
    }

    @Test
    void aLostHomeCannotLeaveGuestsOnItsReplacement() {
        final UUID owner = new UUID(0, 1);
        final UUID guest = new UUID(0, 2);
        final HomeData original = new HomeData();
        for (String name : List.of("base", "mine")) {
            original.setHome(owner, name, location(1), 2);
            original.grant(owner, name, List.of(guest));
        }
        final var saved =
                HomeData.TYPE.codec().encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        saved.getAsJsonObject()
                .getAsJsonObject("homes")
                .getAsJsonObject(owner.toString())
                .getAsJsonObject("base")
                .addProperty("dimension", "invalid dimension");
        final var decoded = HomeData.TYPE.codec().parse(JsonOps.INSTANCE, saved);
        assertTrue(decoded.error().isPresent());
        final HomeData recovered = decoded.resultOrPartial(error -> {}).orElseThrow();
        assertTrue(recovered.getHome(owner, "base").isEmpty());
        assertEquals(
                HomeData.EnumSetResult.CREATED, recovered.setHome(owner, "base", location(2), 2));
        final HomeData restored = roundTrip(recovered);
        assertFalse(restored.allows(owner, "base", guest));
        assertTrue(restored.guests(owner, "base").isEmpty());
        assertTrue(restored.allows(owner, "mine", guest));
    }

    @Test
    void homesSavedWithOnlyABlockKeepThatBlock() {
        final var json =
                JsonParser.parseString(
                        "{\"dimension\": \"minecraft:overworld\", \"position\": [1, 2, 3]}");
        final HomeLocation home = HomeLocation.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(Optional.of(new BlockPos(1, 2, 3)), home.position().right());
        final var saved =
                HomeLocation.CODEC
                        .encodeStart(JsonOps.INSTANCE, home)
                        .getOrThrow()
                        .getAsJsonObject();
        assertEquals(json.getAsJsonObject().get("position"), saved.get("position"));
        assertFalse(saved.has("pos"));
    }

    private static HomeData roundTrip(final HomeData data) {
        final var json = HomeData.TYPE.codec().encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        return HomeData.TYPE.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    private static HomeLocation location(final int coordinate) {
        return new HomeLocation(
                Identifier.withDefaultNamespace("overworld"),
                new Vec3(coordinate, coordinate, coordinate),
                0.0F,
                0.0F);
    }
}
