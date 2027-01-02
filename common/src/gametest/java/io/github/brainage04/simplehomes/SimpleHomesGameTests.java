package io.github.brainage04.simplehomes;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.serialization.JsonOps;
import io.github.brainage04.brainagelib.gametest.CapturedCommandOutput;
import io.github.brainage04.brainagelib.gametest.CommandAnswers;
import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.brainagelib.help.ServerModHelpRegistry;
import io.netty.util.ReferenceCountUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.CachedUserNameToIdResolver;
import net.minecraft.server.players.NameAndId;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class SimpleHomesGameTests {
    private SimpleHomesGameTests() {}

    public static void commandsNormalizeNamesAndEnforceLimits(final GameTestHelper helper) {
        try (GameTestPlayer mock = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = mock.player();
            final HomeData data = HomeData.get(helper.getLevel().getServer());
            final BlockPos target = helper.absolutePos(new BlockPos(2, 2, 2));
            player.teleportTo(target.getX() + 0.25D, target.getY(), target.getZ() + 0.75D);
            player.setYRot(70.0F);
            player.setXRot(-15.0F);
            helper.assertTrue(
                    execute(helper, player, "sethome BaSe_1") == 1,
                    "A valid mixed-case home must be created");
            final HomeLocation home = data.getHome(player.getUUID(), "base_1").orElseThrow();
            helper.assertTrue(
                    home.position()
                                    .left()
                                    .equals(
                                            Optional.of(
                                                    new Vec3(
                                                            target.getX() + 0.25D,
                                                            target.getY(),
                                                            target.getZ() + 0.75D)))
                            && home.yaw() == 70.0F
                            && home.pitch() == -15.0F,
                    "The command must save the exact position and rotation");
            helper.assertTrue(
                    execute(helper, player, "sethome bad.name") == 0,
                    "Invalid characters must be rejected");
            helper.assertTrue(
                    execute(helper, player, "sethome " + "a".repeat(33)) == 0,
                    "Names beyond 32 characters must be rejected");
            for (int i = 1; i < SimpleHomesConfig.maximumHomes(); i++) {
                execute(helper, player, "sethome home_" + i);
            }
            helper.assertTrue(
                    execute(helper, player, "sethome overflow") == 0,
                    "The command must enforce the configured limit");
            helper.assertTrue(
                    execute(helper, player, "sethome BASE_1") == 1,
                    "Updating at the limit must remain possible");
            player.teleportTo(target.getX() + 15.0D, target.getY(), target.getZ() + 15.0D);
            helper.assertTrue(
                    execute(helper, player, "home BASE_1") == 1,
                    "Home lookup must be case-insensitive");
            helper.assertTrue(
                    player.getX() == target.getX() + 0.25D
                            && player.getY() == target.getY()
                            && player.getZ() == target.getZ() + 0.75D,
                    "The home command must restore the saved position");
            helper.assertTrue(
                    execute(helper, player, "home missing") == 0, "A missing home must fail");
        }
        helper.succeed();
    }

    public static void sharingCommandsEnforceAndRevokeAccess(final GameTestHelper helper) {
        try (GameTestPlayer ownerPlayer = GameTestPlayer.mock(helper);
                GameTestPlayer guestPlayer = GameTestPlayer.mock(helper)) {
            final ServerPlayer owner = ownerPlayer.player();
            final ServerPlayer guest = guestPlayer.player();
            final String tag = "simplehomes_" + owner.getUUID();
            owner.addTag(tag);
            final String guestTag = "simplehomes_" + guest.getUUID();
            guest.addTag(guestTag);
            final String guestSelector = "@a[tag=" + guestTag + "]";
            ownerPlayer.moveTo(helper, new BlockPos(2, 1, 2));
            execute(helper, owner, "sethome base");
            execute(helper, owner, "sethome mine");
            final String sharedHome = "homeof @a[tag=" + tag + "] base";
            helper.assertTrue(
                    execute(helper, guest, sharedHome) == 0, "An uninvited guest must be denied");
            helper.assertTrue(
                    execute(helper, owner, "sharehome base " + guestSelector) == 1,
                    "Sharing must grant access");
            helper.assertTrue(
                    execute(helper, owner, "sharehome base " + guestSelector) == 0,
                    "Duplicate sharing must not count twice");
            helper.assertTrue(
                    execute(helper, guest, sharedHome) == 1, "A shared home must be usable");
            helper.assertTrue(
                    execute(helper, guest, "homeof @a[tag=" + tag + "] mine") == 0,
                    "Other homes must stay private");
            helper.assertTrue(
                    execute(helper, guest, "sharehome base @a[tag=" + tag + "]") == 0,
                    "Guests cannot share another owner's home");
            helper.assertTrue(
                    execute(helper, owner, "sharehome revoke base " + guestSelector) == 1,
                    "Revocation must remove access");
            helper.assertTrue(
                    execute(helper, guest, sharedHome) == 0, "Revoked guests must be denied");
            ownerPlayer.clearMessages();
            execute(helper, owner, "sharehome revoke missing " + guestSelector);
            assertMessage(
                    helper,
                    ownerPlayer,
                    "[SimpleHomes] You do not have a home named 'missing'.",
                    0xFF5555);
            helper.assertTrue(
                    execute(helper, owner, "homeof @a[tag=" + tag + "] base") == 1,
                    "Owners must retain access");
            helper.assertTrue(
                    execute(helper, owner, "homeof @a[tag=" + tag + "] missing") == 0,
                    "An owner's missing home must fail");
            helper.assertTrue(
                    execute(helper, guest, "homeof @a base") == 0,
                    "A selector that matches several players must be refused");
            helper.succeed();
        }
    }

    public static void teleportsAcrossDimensionsAndRejectsMissingDimensions(
            final GameTestHelper helper) {
        final var server = helper.getLevel().getServer();
        final var nether = server.getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "The test server must provide the Nether");
        // The home's chunk is loaded here, so the teleport is immediate; a home whose chunk nobody
        // has loaded is covered by the unloaded-chunk tests.
        nether.getChunk(0, -1);
        try (GameTestPlayer mock = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = mock.player();
            final HomeLocation home =
                    new HomeLocation(
                            Level.NETHER.identifier(),
                            new Vec3(8.5D, 80.0D, -11.5D),
                            65.0F,
                            -25.0F);
            helper.assertTrue(
                    HomeTeleportService.teleport(player, home, "Nether home") == 1,
                    "Cross-dimension teleport must succeed");
            helper.assertTrue(
                    player.level() == nether, "Teleport must restore the saved dimension");
            helper.assertTrue(
                    player.getX() == 8.5D && player.getY() == 80.0D && player.getZ() == -11.5D,
                    "Teleport must restore the position");
            helper.assertTrue(
                    player.getYRot() == 65.0F && player.getXRot() == -25.0F,
                    "Teleport must restore rotation");
            final var before = player.position();
            final HomeLocation missing =
                    new HomeLocation(
                            Identifier.fromNamespaceAndPath("simplehomes", "missing"),
                            Vec3.ZERO,
                            0.0F,
                            0.0F);
            helper.assertTrue(
                    HomeTeleportService.teleport(player, missing, "missing home") == 0,
                    "Unavailable dimensions must fail");
            helper.assertTrue(
                    player.level() == nether && player.position().equals(before),
                    "A failed teleport must not move the player");
            final Identifier dimension = nether.dimension().identifier();
            for (HomeLocation invalid :
                    List.of(
                            new HomeLocation(dimension, new Vec3(Double.NaN, 80, 0), 0, 0),
                            new HomeLocation(dimension, new Vec3(31_000_000, 80, 0), 0, 0),
                            new HomeLocation(dimension, before, Float.POSITIVE_INFINITY, 0),
                            new HomeLocation(dimension, before, 0, Float.NaN))) {
                helper.assertTrue(
                        HomeTeleportService.teleport(player, invalid, "corrupt home") == 0
                                && player.position().equals(before)
                                && player.getYRot() == 65.0F
                                && player.getXRot() == -25.0F,
                        "A corrupt home must not queue a teleport or change the player's pose");
            }
            helper.succeed();
        }
    }

    public static void messagesUseModFeedbackAndHelpIsRegistered(final GameTestHelper helper) {
        try (var owner = GameTestPlayer.join(helper, "HomesOwner").gameMode(GameType.SPECTATOR);
                var guest = GameTestPlayer.join(helper, "HomesGuest").gameMode(GameType.SPECTATOR);
                var second =
                        GameTestPlayer.join(helper, "HomesSecond").gameMode(GameType.SPECTATOR)) {
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, owner.player(), "sethome styled") == 1,
                    "Creating a home must still return 1");
            assertMessage(helper, owner, "[SimpleHomes] Created home 'styled'.", 0x55FF55);
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, owner.player(), "home missing") == 0,
                    "A missing home must still return 0");
            assertMessage(
                    helper,
                    owner,
                    "[SimpleHomes] You do not have a home named 'missing'.",
                    0xFF5555);
            owner.clearMessages();
            final String guestSelector = "@a[name=" + guest.player().getScoreboardName() + "]";
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome styled " + guestSelector) == 1,
                    "Sharing must return the number of players granted");
            assertMessage(
                    helper, owner, "[SimpleHomes] Granted home access for 1 player.", 0x55FF55);
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome styled " + guestSelector) == 0,
                    "Repeated sharing must return 0");
            assertMessage(
                    helper, owner, "[SimpleHomes] Granted home access for 0 players.", 0xFFFFFF);
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome styled @s") == 0,
                    "Sharing with yourself must return 0");
            assertMessage(
                    helper, owner, "[SimpleHomes] Granted home access for 0 players.", 0xFFFFFF);
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome revoke styled " + guestSelector)
                            == 1,
                    "Revoking must return the number of players revoked");
            final String tag = "simplehomes-guests-" + owner.player().getUUID();
            guest.player().addTag(tag);
            second.player().addTag(tag);
            final String guestSelectors = "@a[tag=" + tag + "]";
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome styled " + guestSelectors) == 2,
                    "Sharing must reach both players");
            assertMessage(
                    helper, owner, "[SimpleHomes] Granted home access for 2 players.", 0x55FF55);
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome revoke styled " + guestSelectors)
                            == 2,
                    "Revoking must reach both players");
            assertMessage(
                    helper, owner, "[SimpleHomes] Revoked home access for 2 players.", 0x55FF55);
            owner.clearMessages();
            owner.command("simplehomes help");
            helper.assertTrue(
                    owner.messageTexts().contains("/sethome <name> - create or move a home"),
                    "/simplehomes help must list the commands, got " + owner.messageTexts());
            helper.assertTrue(
                    owner.messageTexts().stream().noneMatch(text -> text.contains("config")),
                    "Players must not see operator commands, got " + owner.messageTexts());
        }
        helper.assertTrue(
                ServerModHelpRegistry.entries().stream()
                        .anyMatch(
                                entry ->
                                        entry.modId().equals(SimpleHomes.MOD_ID)
                                                && entry.helpCommand().equals("/simplehomes help")
                                                && "/simplehomes config"
                                                        .equals(entry.adminConfigCommand())),
                "SimpleHomes must be registered in /brainagelib");
        final var output = new CapturedCommandOutput();
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        output.source(helper.getLevel().getServer()), "brainagelib");
        helper.assertTrue(
                output.text()
                        .contains(
                                "SimpleHomes: Adds named, persistent homes that you can share with other players. /simplehomes help"),
                "/brainagelib must list SimpleHomes, got " + output.text());
        helper.succeed();
    }

    public static void everyCommandAnswersInTheSharedStyle(final GameTestHelper helper) {
        try (var owner = GameTestPlayer.join(helper, "HomesStyle").gameMode(GameType.SPECTATOR);
                var guest =
                        GameTestPlayer.join(helper, "HomesStyled").gameMode(GameType.SPECTATOR)) {
            helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
            owner.moveTo(helper, new BlockPos(1, 2, 1));
            guest.moveTo(helper, new BlockPos(1, 2, 1));
            guest.clearMessages();
            CommandAnswers.check(
                    owner,
                    Set.of("sethome", "home", "homeof", "sharehome", "simplehomes"),
                    List.of(
                            "sethome style",
                            "home style",
                            "home missing",
                            "homeof HomesStyled style",
                            "sharehome style HomesStyled",
                            "sharehome revoke style HomesStyled",
                            "simplehomes",
                            "simplehomes help",
                            "simplehomes config",
                            "simplehomes config status",
                            "simplehomes config maximum_homes",
                            "simplehomes config maximum_homes status",
                            "simplehomes config maximum_homes " + SimpleHomesConfig.maximumHomes(),
                            "simplehomes config reset_fall",
                            "simplehomes config reset_fall status",
                            "simplehomes config reset_fall enable",
                            "simplehomes config reset_fall disable",
                            "simplehomes config reset_fall toggle",
                            "simplehomes config reload"));
            helper.assertTrue(guest.clicks() == 0, "Nobody else may hear the clicks");
            // The check above has every permission, and ordinary players need none.
            answers(helper, owner, "sethome style", "Updated home 'style'.");
            answers(helper, owner, "home style", "Teleported to home 'style'.");
            answers(
                    helper,
                    owner,
                    "sharehome style HomesStyled",
                    "Granted home access for 1 player.");
            answers(
                    helper,
                    guest,
                    "homeof HomesStyle style",
                    "Teleported to HomesStyle's home 'style'.");
            answers(
                    helper,
                    owner,
                    "sharehome revoke style HomesStyled",
                    "Revoked home access for 1 player.");
            answers(
                    helper,
                    guest,
                    "homeof HomesStyle style",
                    "HomesStyle has not shared home 'style' with you.");
        }
        helper.succeed();
    }

    /** Runs the command as the player types it, without extra permissions. */
    private static void answers(
            final GameTestHelper helper,
            final GameTestPlayer player,
            final String command,
            final String answer) {
        player.clearMessages();
        player.command(command);
        helper.assertTrue(
                player.received("[SimpleHomes] " + answer),
                "/" + command + " must answer \"" + answer + "\", got " + player.messageTexts());
    }

    private static void assertMessage(
            final GameTestHelper helper,
            final GameTestPlayer player,
            final String text,
            final int bodyColor) {
        final List<Component> messages = player.messages();
        helper.assertTrue(
                messages.size() == 1 && messages.getFirst().getString().equals(text),
                "Expected only \"" + text + "\", got " + player.messageTexts());
        final List<Integer> colors = new ArrayList<>();
        messages.getFirst()
                .visit(
                        (style, segment) -> {
                            if (!segment.isEmpty()) {
                                colors.add(style.getColor().getValue());
                            }
                            return Optional.empty();
                        },
                        Style.EMPTY);
        helper.assertTrue(
                colors.equals(List.of(0xAAAAAA, bodyColor)),
                "Expected a grey prefix and a coloured body for \"" + text + "\", got " + colors);
    }

    public static void theConfigCommandChangesTheHomeLimit(final GameTestHelper helper) {
        final int before = SimpleHomesConfig.maximumHomes();
        try (var player = GameTestPlayer.join(helper, "HomesConfig")) {
            final CommandSourceStack operator =
                    player.player()
                            .createCommandSourceStack()
                            .withPermission(PermissionSet.ALL_PERMISSIONS);
            final var commands = helper.getLevel().getServer().getCommands();
            commands.performPrefixedCommand(operator, "simplehomes config maximum_homes 1");
            try {
                helper.assertTrue(
                        execute(helper, player.player(), "sethome one") == 1
                                && execute(helper, player.player(), "sethome two") == 0,
                        "The new limit must apply at once");
                helper.assertTrue(
                        player.received("[SimpleHomes] You already have the maximum of 1 home."),
                        "One home is not \"homes\", got " + player.messageTexts());
                player.clearMessages();
                commands.performPrefixedCommand(operator, "simplehomes help");
                helper.assertTrue(
                        player.messageTexts().contains("You can have up to 1 home."),
                        "The help must show the new limit, got " + player.messageTexts());
            } finally {
                commands.performPrefixedCommand(
                        operator, "simplehomes config maximum_homes " + before);
            }
        }
        helper.succeed();
    }

    public static void rejectedTeleportDoesNotReportSuccess(final GameTestHelper helper) {
        try (GameTestPlayer mock = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = mock.player();
            final var before = player.position();
            player.discard();
            final HomeLocation home =
                    new HomeLocation(
                            helper.getLevel().dimension().identifier(),
                            Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))),
                            0.0F,
                            0.0F);
            helper.assertTrue(
                    HomeTeleportService.teleport(player, home, "test home") == 0,
                    "A teleport rejected by Minecraft must not return success");
            helper.assertTrue(
                    player.position().equals(before),
                    "A rejected teleport must not move the player");
        }
        helper.succeed();
    }

    public static void homesLandWhereThePlayerStood(final GameTestHelper helper) {
        final List<Block> blocks = List.of(Blocks.FARMLAND, Blocks.DIRT_PATH, Blocks.SOUL_SAND);
        final List<Double> heights = List.of(15.0D / 16.0D, 15.0D / 16.0D, 14.0D / 16.0D);
        try (GameTestPlayer mock = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = mock.player();
            for (int i = 0; i < blocks.size(); i++) {
                final BlockPos block = new BlockPos(1 + 2 * i, 1, 1);
                helper.setBlock(block, blocks.get(i));
                final BlockPos absolute = helper.absolutePos(block);
                final Vec3 standing =
                        new Vec3(
                                absolute.getX() + 0.9D,
                                absolute.getY() + heights.get(i),
                                absolute.getZ() + 0.2D);
                player.teleportTo(standing.x(), standing.y(), standing.z());
                final String name = "short_" + i;
                helper.assertTrue(
                        execute(helper, player, "sethome " + name) == 1,
                        "/sethome must work on " + blocks.get(i));
                player.teleportTo(standing.x() + 20.0D, standing.y(), standing.z() + 20.0D);
                helper.assertTrue(
                        execute(helper, player, "home " + name) == 1,
                        "/home must work on " + blocks.get(i));
                helper.assertTrue(
                        player.position().equals(standing),
                        "/home must land where /sethome stood on "
                                + blocks.get(i)
                                + ": expected "
                                + standing
                                + ", landed on "
                                + player.position());
            }
        }
        helper.succeed();
    }

    public static void obstructedHomesFailWithoutMovingThePlayer(final GameTestHelper helper) {
        try (GameTestPlayer owner = GameTestPlayer.join(helper, "HomesBuiltOver")) {
            final ServerPlayer player = owner.player();
            final BlockPos home = new BlockPos(2, 1, 2);
            owner.moveTo(helper, home);
            helper.assertTrue(
                    execute(helper, player, "sethome base") == 1, "/sethome must create the home");
            final BlockPos gap = new BlockPos(4, 1, 2);
            owner.moveTo(helper, gap);
            helper.assertTrue(
                    execute(helper, player, "sethome gap") == 1, "/sethome must create the home");
            helper.setBlock(home, Blocks.STONE);
            helper.setBlock(home.above(), Blocks.STONE);
            helper.setBlock(gap.above(), Blocks.STONE);
            owner.moveTo(helper, new BlockPos(6, 1, 6));
            final Vec3 before = player.position();
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, player, "home base") == 0, "An obstructed home must fail");
            helper.assertTrue(
                    player.position().equals(before),
                    "An obstructed home must not move the player");
            assertMessage(
                    helper,
                    owner,
                    "[SimpleHomes] Could not teleport to home 'base' because it is obstructed."
                            + " Run the command again within 30 seconds to teleport anyway.",
                    0xFF5555);
            helper.assertTrue(
                    execute(helper, player, "home base") == 1
                            && player.position()
                                    .equals(Vec3.atBottomCenterOf(helper.absolutePos(home))),
                    "The same command again must go there anyway");
            helper.assertTrue(
                    execute(helper, player, "home base") == 0, "That must count only once");
            owner.moveTo(helper, home.east());
            helper.setBlock(home.east(), Blocks.LAVA);
            helper.assertTrue(
                    execute(helper, player, "sethome base") == 1
                            && execute(helper, player, "home base") == 0,
                    "A home set at a new place must get a new warning");
            helper.assertTrue(
                    execute(helper, player, "home gap") == 1,
                    "A one-block gap must still work, since the player can crawl there");
        }
        helper.succeed();
    }

    // The GameTest server runs its ticks as fast as it can, measured between 20 and 7000 ticks a
    // second on the machines that ran these tests on 14 Nov 2026, so a tick budget cannot bound a
    // wait for a chunk load: the load needs wall time, and the test itself checks that instead.
    // Two minutes, because one far chunk took longer than 30 s to load while the two other tests
    // waiting on far chunks in the same batch finished.
    private static final long LOAD_TIMEOUT_NANOS = 120_000_000_000L;

    private static void assertStillLoading(final GameTestHelper helper, final long started) {
        if (System.nanoTime() - started > LOAD_TIMEOUT_NANOS) {
            helper.fail("The chunk did not load or unload within 2 min of wall time");
        }
    }

    public static void homesInUnloadedChunksTeleportAfterLoadingThem(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        // Closed inside the final assertion, which runs after this method has returned.
        final GameTestPlayer owner = GameTestPlayer.join(helper, "HomesFaraway");
        final ServerPlayer player = owner.player();
        owner.moveTo(helper, new BlockPos(2, 1, 2));
        final BlockPos here = helper.absolutePos(new BlockPos(2, 1, 2));
        // The GameTest world is flat (WorldPresets.FLAT_ALL_DIMENSIONS, GameTestServer.java:122),
        // so the surface of a chunk far away is at the surface height here.
        final BlockPos far =
                new BlockPos(
                        here.getX() + 100_000,
                        level.getHeight(Heightmap.Types.MOTION_BLOCKING, here.getX(), here.getZ()),
                        here.getZ());
        final int farChunkX = SectionPos.blockToSectionCoord(far.getX());
        final int farChunkZ = SectionPos.blockToSectionCoord(far.getZ());
        helper.assertTrue(
                !level.hasChunk(farChunkX, farChunkZ),
                "The home's chunk must not be loaded before /home");
        final Vec3 expected = Vec3.atBottomCenterOf(far);
        HomeData.get(level.getServer())
                .setHome(
                        player.getUUID(),
                        "far",
                        new HomeLocation(level.dimension().identifier(), expected, 0.0F, 0.0F),
                        SimpleHomesConfig.maximumHomes());
        helper.assertTrue(
                execute(helper, player, "home far") == 1,
                "A home in a chunk nobody loaded must be accepted: its chunk is loaded first, as"
                        + " vanilla's spawn search does");
        // The chunk ticket is given back once the teleport attempt is done, and a joined test
        // player never adds the ticket of its own position (its connection does not tick), so the
        // chunk being loaded again is not what this waits for: the arrival is.
        final long started = System.nanoTime();
        helper.succeedWhen(
                () -> {
                    assertStillLoading(helper, started);
                    helper.assertTrue(
                            player.position().equals(expected),
                            "The player must arrive at the home: expected "
                                    + expected
                                    + ", landed on "
                                    + player.position());
                    owner.close();
                });
    }

    public static void homeofFindsOwnersWithoutAskingMojang(final GameTestHelper helper) {
        final HomeData data = HomeData.get(helper.getLevel().getServer());
        try (GameTestPlayer guest = GameTestPlayer.join(helper, "HomesVisitor")) {
            final ServerPlayer visitor = guest.player();
            guest.moveTo(helper, new BlockPos(1, 1, 1));
            try (GameTestPlayer owner = GameTestPlayer.join(helper, "HomesAway")) {
                owner.moveTo(helper, new BlockPos(3, 1, 3));
                helper.assertTrue(
                        execute(helper, owner.player(), "sethome base") == 1,
                        "/sethome must create the home");
                helper.assertTrue(
                        execute(helper, owner.player(), "sharehome base HomesVisitor") == 1,
                        "Sharing with an online player by name must work");
            }
            helper.assertTrue(
                    execute(helper, visitor, "homeof HomesAway base") == 1,
                    "A guest must reach the shared home of an owner who is offline");

            final UUID unknown = UUIDUtil.createOfflinePlayerUUID("HomesNeverSeen");
            guest.moveTo(helper, new BlockPos(1, 1, 1));
            data.setHome(unknown, "base", HomeLocation.from(visitor), 10);
            data.grant(unknown, "base", List.of(visitor.getUUID()));
            guest.moveTo(helper, new BlockPos(5, 1, 5));
            final Vec3 before = visitor.position();
            guest.clearMessages();
            helper.assertTrue(
                    execute(helper, visitor, "homeof HomesNeverSeen base") == 0,
                    "A name the server has not cached must not be looked up");
            helper.assertTrue(
                    visitor.position().equals(before), "An unknown owner must not move the guest");
            assertMessage(
                    helper,
                    guest,
                    "[SimpleHomes] HomesNeverSeen has not shared home 'base' with you.",
                    0xFF5555);

            try (GameTestPlayer hider = GameTestPlayer.join(helper, "HomesHider")) {
                hider.moveTo(helper, new BlockPos(3, 1, 1));
                helper.assertTrue(
                        execute(helper, hider.player(), "sethome base") == 1,
                        "/sethome must create the home");
                guest.clearMessages();
                execute(helper, visitor, "homeof HomesHider base");
                final String unshared = guest.messageTexts().getLast();
                guest.clearMessages();
                execute(helper, visitor, "homeof HomesHider vault");
                final String missing = guest.messageTexts().getLast();
                helper.assertTrue(
                        missing.equals(unshared.replace("'base'", "'vault'")),
                        "An unshared home and a missing one must give the same answer, got \""
                                + unshared
                                + "\" and \""
                                + missing
                                + "\"");
            }
        }
        helper.succeed();
    }

    public static void homeCommandsCheckDropsAndResetFalls(final GameTestHelper helper) {
        final BlockPos floor = new BlockPos(3, 0, 3);
        helper.setBlock(floor, Blocks.STONE);
        try (var owner = GameTestPlayer.join(helper, "HomesHigh").gameMode(GameType.SURVIVAL);
                var guest = GameTestPlayer.join(helper, "HomesBelow").gameMode(GameType.SURVIVAL)) {
            owner.moveTo(helper, floor.above(6));
            final Vec3 high = owner.player().position();
            execute(helper, owner.player(), "sethome ledge");
            execute(helper, owner.player(), "sharehome ledge HomesBelow");
            owner.moveTo(helper, floor.above());
            guest.moveTo(helper, floor.above());
            final Vec3 start = owner.player().position();
            final ServerPlayer player = owner.player();
            player.fallDistance = 12;
            helper.assertTrue(
                    execute(helper, player, "home ledge") == 0
                            && player.position().equals(start)
                            && player.fallDistance == 12,
                    "A harmful drop must be refused without clearing the fall");
            helper.assertTrue(
                    execute(helper, player, "home ledge") == 1
                            && player.position().equals(high)
                            && player.fallDistance == 0,
                    "Confirming the warning must reset the fall on arrival");
            final var commands = helper.getLevel().getServer().getCommands();
            final CommandSourceStack operator =
                    player.createCommandSourceStack().withPermission(PermissionSet.ALL_PERMISSIONS);
            final String setting = "simplehomes config reset_fall ";
            try {
                commands.performPrefixedCommand(operator, setting + "disable");
                commands.performPrefixedCommand(operator, "simplehomes config reload");
                guest.player().fallDistance = 12;
                final String shared = "homeof HomesHigh ledge";
                helper.assertTrue(
                        execute(helper, guest.player(), shared) == 0
                                && guest.player().position().equals(start),
                        "Keeping falls must not bypass the shared home's drop check");
                helper.assertTrue(
                        execute(helper, guest.player(), shared) == 1
                                && guest.player().position().equals(high)
                                && guest.player().fallDistance == 12,
                        "The guest must keep their fall after the setting is saved and reloaded");
            } finally {
                commands.performPrefixedCommand(operator, setting + "enable");
            }
        }
        helper.succeed();
    }

    public static void ownersRevokeGuestsWhoAreOffline(final GameTestHelper helper) {
        final GameProfile leaver = new GameProfile(UUID.randomUUID(), "HomesLeaver");
        checkDedicatedCache(helper, new NameAndId(leaver));
        try (GameTestPlayer owner = GameTestPlayer.join(helper, "HomesKeeper")) {
            owner.moveTo(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(
                    execute(helper, owner.player(), "sethome base") == 1,
                    "/sethome must create the home");
            try (GameTestPlayer guest = GameTestPlayer.join(helper, leaver)) {
                final String share = "sharehome base " + guest.player().getScoreboardName();
                helper.assertTrue(
                        execute(helper, owner.player(), share) == 1,
                        "Sharing with an online player by name must work");
            }
            // Nothing is typed after the home name, so the completion has to come from the home
            // branch itself; while "/sharehome revoke <players>" existed, brigadier kept that
            // branch's suggestion provider instead and listed nothing.
            final List<String> suggested =
                    suggestions(helper, owner.player(), "sharehome revoke base ");
            helper.assertTrue(
                    suggested.contains("HomesLeaver"),
                    "Revoke must suggest the offline guest before anything is typed, got "
                            + suggested);
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome revoke base HomesLeaver") == 1,
                    "An owner must be able to revoke a guest who is offline");
            try (GameTestPlayer rejoined = GameTestPlayer.join(helper, leaver)) {
                rejoined.moveTo(helper, new BlockPos(5, 1, 5));
                helper.assertTrue(
                        execute(helper, rejoined.player(), "homeof HomesKeeper base") == 0,
                        "A revoked guest must be denied after rejoining");
            }
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome base HomesLeaver") == 1,
                    "A cached guest can receive access while offline");
            try (GameTestPlayer guest = GameTestPlayer.join(helper, leaver)) {
                guest.moveTo(helper, new BlockPos(5, 1, 5));
                helper.assertTrue(
                        execute(helper, guest.player(), "homeof HomesKeeper base") == 1
                                && guest.player().position().equals(owner.player().position()),
                        "The returning guest must reach the shared home");
            }
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, owner.player(), "sharehome base HomesNotCached") == 0
                            && owner.messageTexts().stream()
                                    .anyMatch(
                                            text ->
                                                    text.contains(
                                                            "does not remember HomesNotCached")),
                    "An unknown name must be distinguished from an existing grant");
        }
        helper.succeed();
    }

    private static void checkDedicatedCache(final GameTestHelper helper, final NameAndId guest) {
        try {
            final Path directory = Files.createTempDirectory("simplehomes");
            final Path file = directory.resolve("usercache.json");
            try {
                final CachedUserNameToIdResolver cache =
                        new CachedUserNameToIdResolver(
                                helper.getLevel().getServer().services().profileRepository(),
                                file.toFile());
                cache.add(guest);
                helper.assertTrue(
                        HomeCommandRegistration.offlineGuest(cache, "homesleaver")
                                .equals(List.of(guest)),
                        "Offline sharing must match a cached name regardless of case");
                cache.add(new NameAndId(guest.id(), "RenamedGuest"));
                helper.assertTrue(
                        HomeCommandRegistration.offlineGuest(cache, "homesleaver").isEmpty(),
                        "A former name must not grant access to the renamed player");
                helper.assertTrue(
                        HomeCommandRegistration.offlineGuest(cache, "HomesNotCached").isEmpty(),
                        "An unknown name must not select a guest");
            } finally {
                Files.deleteIfExists(file);
                Files.delete(directory);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    public static void homeofRefusesTwoOwnersWithTheSameName(final GameTestHelper helper) {
        // Two players whose cached name is the same: one was renamed and another took the name.
        // Joining both puts each UUID in the name cache under that one name
        // (PlayerList.placeNewPlayer, PlayerList.java:149-152).
        try (GameTestPlayer guest = GameTestPlayer.join(helper, "HomesTwinGuest");
                GameTestPlayer first = GameTestPlayer.join(helper, "HomesTwin");
                GameTestPlayer second = GameTestPlayer.join(helper, "HomesTwin")) {
            final ServerPlayer visitor = guest.player();
            guest.moveTo(helper, new BlockPos(1, 1, 1));
            for (GameTestPlayer owner : List.of(first, second)) {
                owner.moveTo(helper, new BlockPos(3, 1, 3));
                helper.assertTrue(
                        execute(helper, owner.player(), "sethome base") == 1,
                        "/sethome must create the home");
                helper.assertTrue(
                        execute(
                                        helper,
                                        owner.player(),
                                        "sharehome base " + visitor.getScoreboardName())
                                == 1,
                        "Sharing with an online player by name must work");
            }
            guest.clearMessages();
            final Vec3 before = visitor.position();
            helper.assertTrue(
                    execute(helper, visitor, "homeof HomesTwin base") == 0,
                    "Two owners of that name must be refused");
            helper.assertTrue(
                    visitor.position().equals(before), "A refused /homeof must not move the guest");
            assertMessage(helper, guest, "[SimpleHomes] Select exactly one home owner.", 0xFF5555);
        }
        helper.succeed();
    }

    public static void playerOnlyCommandsAnswerNonPlayersThroughModFeedback(
            final GameTestHelper helper) {
        final var server = helper.getLevel().getServer();
        for (String command : List.of("sethome base", "home base", "sharehome base @a")) {
            final var output = new CapturedCommandOutput();
            server.getCommands().performPrefixedCommand(output.source(server), command);
            helper.assertTrue(
                    output.text().equals("[SimpleHomes] This command can only be used by players!"),
                    "/"
                            + command
                            + " from the console must get BrainageLib's shared players-only"
                            + " message, got "
                            + output.text());
        }
        helper.succeed();
    }

    public static void revokeIsRefusedAsANewHomeName(final GameTestHelper helper) {
        try (GameTestPlayer owner = GameTestPlayer.join(helper, "HomesReserved")) {
            final ServerPlayer player = owner.player();
            owner.moveTo(helper, new BlockPos(2, 1, 2));
            owner.clearMessages();
            helper.assertTrue(
                    execute(helper, player, "sethome revoke") == 0,
                    "A home may not be named 'revoke'");
            assertMessage(
                    helper,
                    owner,
                    "[SimpleHomes] The name 'revoke' is reserved by /sharehome revoke. Choose"
                            + " another name.",
                    0xFF5555);
            helper.assertTrue(
                    HomeData.get(helper.getLevel().getServer())
                            .getHome(player.getUUID(), "revoke")
                            .isEmpty(),
                    "Nothing may be stored under the reserved name");
        }
        helper.succeed();
    }

    public static void commandsClickForThePlayerThroughModFeedback(final GameTestHelper helper) {
        try (GameTestPlayer clicked = GameTestPlayer.join(helper, "HomesClicked")) {
            clicked.moveTo(helper, new BlockPos(2, 1, 2));
            clicked.clearMessages();
            clicked.command("sethome clicky");
            final Sent sent = drain(clicked);
            helper.assertTrue(
                    sent.messages().equals(List.of("[SimpleHomes] Created home 'clicky'.")),
                    "The command must answer the player, got " + sent.messages());
            helper.assertTrue(
                    sent.sounds().size() == 1,
                    "A player command must send one click sound, got " + sent.sounds().size());
            final ClientboundSoundPacket click = sent.sounds().getFirst();
            helper.assertTrue(
                    click.getSound()
                                    .value()
                                    .location()
                                    .equals(SoundEvents.UI_BUTTON_CLICK.value().location())
                            && click.getSource() == SoundSource.UI,
                    "The click must be vanilla's UI button click, got "
                            + click.getSound().value().location()
                            + " on "
                            + click.getSource());
        }
        helper.succeed();
    }

    public static void aHomeSavedUnderTheReservedNameStaysUsable(final GameTestHelper helper) {
        try (GameTestPlayer ownerPlayer = GameTestPlayer.join(helper, "HomesOld");
                GameTestPlayer guestPlayer = GameTestPlayer.join(helper, "HomesOldGuest")) {
            final ServerPlayer owner = ownerPlayer.player();
            final ServerPlayer guest = guestPlayer.player();
            final String tag = "simplehomes_" + owner.getUUID();
            owner.addTag(tag);
            ownerPlayer.moveTo(helper, new BlockPos(2, 1, 2));
            // How a home saved by a build that still allowed the name is stored.
            final HomeData data = HomeData.get(helper.getLevel().getServer());
            data.setHome(
                    owner.getUUID(),
                    "revoke",
                    HomeLocation.from(owner),
                    SimpleHomesConfig.maximumHomes());
            helper.assertTrue(
                    execute(helper, owner, "home revoke") == 1,
                    "A home saved as 'revoke' must still teleport");
            helper.assertTrue(
                    isUsageError(helper, owner, "sharehome revoke " + guest.getScoreboardName()),
                    "Granting access to a home named 'revoke' has no command any more");
            data.grant(owner.getUUID(), "revoke", List.of(guest.getUUID()));
            helper.assertTrue(
                    execute(helper, guest, "homeof @a[tag=" + tag + "] revoke") == 1,
                    "The guest must reach it");
            helper.assertTrue(
                    execute(helper, owner, "sharehome revoke revoke " + guest.getScoreboardName())
                            == 1,
                    "Its access must still be revocable");
            helper.assertTrue(
                    execute(helper, guest, "homeof @a[tag=" + tag + "] revoke") == 0,
                    "The guest must be denied after the revocation");
            ownerPlayer.clearMessages();
            helper.assertTrue(
                    execute(helper, owner, "sethome revoke") == 0,
                    "The home can no longer be moved to the reserved name");
            helper.assertTrue(
                    data.getHome(owner.getUUID(), "revoke").isPresent(),
                    "The stored home must survive the refused update");
        }
        helper.succeed();
    }

    public static void sharehomeRevokeSuggestsHomeNamesBeforeAnythingIsTyped(
            final GameTestHelper helper) {
        try (GameTestPlayer owner = GameTestPlayer.join(helper, "HomesSuggests")) {
            final ServerPlayer player = owner.player();
            owner.moveTo(helper, new BlockPos(2, 1, 2));
            helper.assertTrue(
                    execute(helper, player, "sethome base") == 1, "/sethome must create the home");
            helper.assertTrue(
                    execute(helper, player, "sethome mine") == 1, "/sethome must create the home");
            final List<String> suggested = suggestions(helper, player, "sharehome revoke ");
            helper.assertTrue(
                    suggested.equals(List.of("base", "mine")),
                    "/sharehome revoke must suggest the home names before anything is typed, got "
                            + suggested);
        }
        helper.succeed();
    }

    private record Sent(List<String> messages, List<ClientboundSoundPacket> sounds) {}

    /** Everything the player's client was sent since the last drain, waiting for nothing. */
    private static Sent drain(final GameTestPlayer player) {
        final List<String> messages = new ArrayList<>();
        final List<ClientboundSoundPacket> sounds = new ArrayList<>();
        player.channel().runPendingTasks();
        player.channel().flushOutbound();
        Object outbound;
        while ((outbound = player.channel().readOutbound()) != null) {
            if (outbound
                    instanceof ClientboundSystemChatPacket(Component content, boolean overlay)) {
                if (!overlay) {
                    messages.add(content.getString());
                }
            } else if (outbound instanceof ClientboundSoundPacket sound) {
                sounds.add(sound);
            }
            ReferenceCountUtil.release(outbound);
        }
        return new Sent(messages, sounds);
    }

    public static void anOldBlockOnlyHomeInAnUnloadedChunkLandsOnItsBlock(
            final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        // Closed inside the final step, which runs after this method has returned.
        final GameTestPlayer owner = GameTestPlayer.join(helper, "HomesOldFar");
        final ServerPlayer player = owner.player();
        owner.moveTo(helper, new BlockPos(2, 1, 2));
        final BlockPos here = helper.absolutePos(new BlockPos(2, 1, 2));
        final BlockPos far =
                new BlockPos(
                        here.getX() + 100_000,
                        level.getHeight(Heightmap.Types.MOTION_BLOCKING, here.getX(), here.getZ()),
                        here.getZ() + 24_000);
        final int chunkX = SectionPos.blockToSectionCoord(far.getX());
        final int chunkZ = SectionPos.blockToSectionCoord(far.getZ());
        helper.assertTrue(
                !level.hasChunk(chunkX, chunkZ),
                "The home's chunk must not be loaded before /home");
        // A bottom slab in the home block: the floor rule lands on it, half a block up, where the
        // block's bottom centre that needs no world is inside it. Placing it loads the chunk, so
        // the steps below wait for the chunk to unload before /home.
        level.setBlock(far, Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
        // A home saved by a build that stored only the block.
        HomeData.get(level.getServer())
                .setHome(
                        player.getUUID(),
                        "old",
                        HomeLocation.CODEC
                                .parse(
                                        JsonOps.INSTANCE,
                                        JsonParser.parseString(
                                                "{\"dimension\": \""
                                                        + level.dimension().identifier()
                                                        + "\", \"position\": ["
                                                        + far.getX()
                                                        + ", "
                                                        + far.getY()
                                                        + ", "
                                                        + far.getZ()
                                                        + "]}"))
                                .getOrThrow(),
                        SimpleHomesConfig.maximumHomes());
        final Vec3 expected = Vec3.upFromBottomCenterOf(far, 0.5D);
        final long started = System.nanoTime();
        helper.startSequence()
                .thenWaitUntil(
                        () -> {
                            assertStillLoading(helper, started);
                            helper.assertTrue(
                                    level.getChunkSource().getChunkNow(chunkX, chunkZ) == null,
                                    "The home's chunk must unload before /home");
                        })
                .thenExecute(
                        () ->
                                helper.assertTrue(
                                        execute(helper, player, "home old") == 1,
                                        "An old home in a chunk nobody loaded must be accepted"
                                                + " while its chunk loads"))
                .thenWaitUntil(
                        () -> {
                            assertStillLoading(helper, started);
                            helper.assertTrue(
                                    player.position().equals(expected),
                                    "It must land on the slab in its block, the floor rule"
                                            + " reading the loaded chunk: expected "
                                            + expected
                                            + ", landed on "
                                            + player.position()
                                            + ", messages "
                                            + owner.messageTexts());
                        })
                .thenExecute(owner::close)
                .thenSucceed();
    }

    private static List<String> suggestions(
            final GameTestHelper helper, final ServerPlayer player, final String input) {
        final var server = helper.getLevel().getServer();
        final var dispatcher = server.getCommands().getDispatcher();
        final var parse =
                dispatcher.parse(input, server.createCommandSourceStack().withEntity(player));
        return dispatcher.getCompletionSuggestions(parse).join().getList().stream()
                .map(Suggestion::getText)
                .toList();
    }

    private static boolean isUsageError(
            final GameTestHelper helper, final ServerPlayer player, final String command) {
        final var server = helper.getLevel().getServer();
        try {
            server.getCommands()
                    .getDispatcher()
                    .execute(command, server.createCommandSourceStack().withEntity(player));
            return false;
        } catch (CommandSyntaxException exception) {
            return true;
        }
    }

    private static int execute(
            final GameTestHelper helper, final ServerPlayer player, final String command) {
        final var server = helper.getLevel().getServer();
        try {
            return server.getCommands()
                    .getDispatcher()
                    .execute(command, server.createCommandSourceStack().withEntity(player));
        } catch (CommandSyntaxException exception) {
            throw new IllegalStateException("Could not execute /" + command, exception);
        }
    }
}
