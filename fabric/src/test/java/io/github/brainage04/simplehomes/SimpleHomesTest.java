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
    void writesTheDefaultAndReadsAnEditedFileOnReload(@TempDir final Path directory)
            throws IOException {
        final Path config = directory.resolve("simplehomes.json");
        assertTrue(SimpleHomesConfig.initialize(directory));
        assertEquals(SimpleHomesConfig.DEFAULT_MAXIMUM_HOMES, SimpleHomesConfig.maximumHomes());
        assertEquals("{\n  \"maximumHomes\": 10\n}\n", Files.readString(config));
        Files.writeString(config, "{\"maximumHomes\":3}");
        assertEquals(SimpleHomesConfig.DEFAULT_MAXIMUM_HOMES, SimpleHomesConfig.maximumHomes());
        assertTrue(SimpleHomesConfig.reload());
        assertEquals(3, SimpleHomesConfig.maximumHomes());
    }

    @Test
    void aValidFileIsNeverRewrittenByALoad(@TempDir final Path directory) throws IOException {
        final Path config = directory.resolve("simplehomes.json");
        final String written = "{\n  \"maximumHomes\": 7\n}" + System.lineSeparator();
        Files.writeString(config, written);
        assertTrue(SimpleHomesConfig.initialize(directory));
        assertEquals(7, SimpleHomesConfig.maximumHomes());
        assertEquals(written, Files.readString(config));
        assertTrue(SimpleHomesConfig.reload());
        assertEquals(7, SimpleHomesConfig.maximumHomes());
        assertEquals(written, Files.readString(config));
    }

    @Test
    void aChangedLimitAppliesAtOnceAndIsSaved(@TempDir final Path directory) throws IOException {
        SimpleHomesConfig.initialize(directory);
        assertTrue(SimpleHomesConfig.setMaximumHomes(Integer.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, SimpleHomesConfig.maximumHomes());
        assertTrue(Files.readString(directory.resolve("simplehomes.json")).contains("2147483647"));
        SimpleHomesConfig.initialize(directory);
        assertEquals(Integer.MAX_VALUE, SimpleHomesConfig.maximumHomes());
    }

    @Test
    void aFileThatFailsToLoadKeepsTheLimitAndIsNeverOverwritten(@TempDir final Path directory)
            throws IOException {
        final Path config = directory.resolve("simplehomes.json");
        for (String json :
                List.of(
                        "{",
                        "null",
                        "[]",
                        "{}",
                        "{\"maximumHomes\":0}",
                        "{\"maximumHomes\":-1}",
                        "{\"maximumHomes\":\"bad\"}",
                        "{\"maximumHomes\":1.5}",
                        "{\"maximumHomes\":4294967297}",
                        "{\"maximumHomes\":2147483648}",
                        "{\"maximumHomes\":1e100}")) {
            Files.writeString(config, "{\"maximumHomes\":3}");
            assertTrue(SimpleHomesConfig.initialize(directory));
            Files.writeString(config, json);
            assertFalse(SimpleHomesConfig.reload(), json);
            assertEquals(3, SimpleHomesConfig.maximumHomes(), json);
            assertFalse(SimpleHomesConfig.setMaximumHomes(5), json);
            assertEquals(5, SimpleHomesConfig.maximumHomes(), json);
            assertEquals(json, Files.readString(config));
        }
    }

    @Test
    void aStartupFileThatFailsToLoadReportsItAndKeepsTheDefault(@TempDir final Path directory)
            throws IOException {
        final Path config = directory.resolve("simplehomes.json");
        Files.writeString(config, "{\"maximumHomes\":0}");
        assertFalse(SimpleHomesConfig.initialize(directory));
        assertEquals(SimpleHomesConfig.DEFAULT_MAXIMUM_HOMES, SimpleHomesConfig.maximumHomes());
        assertEquals("{\"maximumHomes\":0}", Files.readString(config));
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
