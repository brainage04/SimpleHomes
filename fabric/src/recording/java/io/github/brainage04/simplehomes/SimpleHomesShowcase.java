package io.github.brainage04.simplehomes;

import io.github.brainage04.brainagelib.gametest.ChatFit;
import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserNameToIdResolver;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The showcase film: one real client and a second, joined player on a dedicated server, in third
 * person.
 *
 * <p>Every place a player stands or lands on is in one chunk, so no scene loads another. Whatever a
 * scene is about, the player does on camera.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class SimpleHomesShowcase {
    private static final String FRIEND = "homeFriend";
    private static final float NORTH = Direction.NORTH.toYRot();
    private static final float EAST = Direction.EAST.toYRot();
    private static final float SOUTH = Direction.SOUTH.toYRot();
    private static final float WEST = Direction.WEST.toYRot();

    /** The camera stands behind the player, who looks past the target so as not to hide it. */
    private static final float ASIDE_YAW = 22.0F;

    private static final float SCENE_PITCH = 8.0F;

    // The vignette starts fully dark on joining and moves 1% closer to the light around the
    // player each tick (Hud.java:1057).
    private static final int VIGNETTE_FADE_TICKS = 300;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int RENDER_IDLE_TICKS = 5;

    /** The TPS on screen covers the last second, and setting up a scene can take one long tick. */
    private static final int SCENE_SETTLE_TICKS = SharedConstants.TICKS_PER_SECOND;

    /** Short, because nothing else moves until the scene's last second starts (R18). */
    private static final int FRIEND_COMMAND_VISIBLE_TICKS = 4;

    private static final int STEP_GAP_TICKS = 8;

    /** The server's answer or a teleport reaches the client within these ticks. */
    private static final int RESULT_TICKS = 3;

    private static final int CABIN_SIZE = 5;
    private static final int CABIN_HEIGHT = 3;
    private static final int RESULT_TIMEOUT_TICKS = 40;
    private static final double ARRIVAL_DISTANCE = 0.1D;

    /** The player starts to sink at once. */
    private static final double IN_LAVA_DISTANCE = 1.0D;

    /** The homes the scenes before the limit have set. */
    private static final int OWN_HOMES = 2;

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final String playerName;
    private final int floor;
    private final Vec3 cabinSpot;
    private final Vec3 friendSpot;

    /** The bottom of a pit one block deep. */
    private final Vec3 unsafeSpot;

    /**
     * The one place of all scenes at the pit. It is in reach of the pit's wall, and over four
     * blocks from where a player arrives, because R12 judges the turn of a shorter teleport.
     */
    private final Vec3 besidePit;

    /**
     * The north wall of the pit. A player looking there uses an item on the wall while the pit is
     * open, and on the block in the pit once it is filled, so no scene has to turn.
     */
    private final Vec3 pitWall;

    private final Vec3 field;

    private SimpleHomesShowcase(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String playerName,
            final int floor) {
        this.context = context;
        this.server = server;
        this.playerName = playerName;
        this.floor = floor;
        this.cabinSpot = this.at(11.5D, 2.5D);
        this.friendSpot = this.at(13.5D, 10.5D);
        this.unsafeSpot = this.at(3.5D, 6.5D).subtract(0.0D, 1.0D, 0.0D);
        this.besidePit = this.at(7.4D, 7.7D);
        this.pitWall = this.at(3.7D, 6.0D).subtract(0.0D, 0.09D, 0.0D);
        this.field = this.at(4.5D, 11.5D);
    }

    public static void run(final ClientGameTestContext context) {
        final String playerName = context.computeOnClient(client -> client.getUser().getName());
        final Properties properties = ClientGameTestServers.flatServerProperties();
        // The friend joins first and takes a slot, so the client needs a second one.
        properties.setProperty("max-players", "2");
        final GameTestPlayer[] friend = new GameTestPlayer[1];
        final int[] floor = new int[1];
        ClientGameTestServers.withDedicatedServer(
                context,
                properties,
                "SimpleHomes recording GameTest",
                server ->
                        server.runOnServer(
                                minecraftServer -> {
                                    final ServerLevel level = minecraftServer.overworld();
                                    floor[0] =
                                            level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
                                    buildWorld(minecraftServer, floor[0]);
                                    friend[0] =
                                            GameTestPlayer.join(
                                                            level,
                                                            UUIDUtil.createOfflineProfile(FRIEND))
                                                    .gameMode(GameType.SURVIVAL);
                                }),
                server -> {
                    try {
                        ClientGameTestCommands.assertCommandTree(
                                context, "sethome", "home", "homeof", "sharehome");
                        final List<String> help =
                                server.computeOnServer(
                                        minecraftServer ->
                                                ChatFit.answer(
                                                        minecraftServer, "simplehomes help"));
                        context.runOnClient(_ -> ChatFit.check(help));
                        new SimpleHomesShowcase(context, server, playerName, floor[0]).film();
                        server.runOnServer(SimpleHomesShowcase::checkOfflineSharing);
                    } finally {
                        server.runOnServer(minecraftServer -> friend[0].close());
                    }
                });
    }

    private static void checkOfflineSharing(final MinecraftServer server) {
        final ServerPlayer owner = player(server, FRIEND);
        final HomeData homes = HomeData.get(server);
        final UserNameToIdResolver names = server.services().nameToIdCache();
        final NameAndId guest = NameAndId.createOffline("Maple");
        names.add(new NameAndId(guest.id(), "OldMaple"));
        names.add(guest);
        server.getCommands()
                .performPrefixedCommand(
                        owner.createCommandSourceStack(), "sharehome cabin OldMaple");
        check(
                !homes.guests(owner.getUUID(), "cabin").contains(guest.id()),
                "Sharing with a former name must not grant access");
        server.getCommands()
                .performPrefixedCommand(owner.createCommandSourceStack(), "sharehome cabin maple");
        check(
                homes.guests(owner.getUUID(), "cabin").contains(guest.id()),
                "Sharing must find an offline guest regardless of case");
    }

    private static void buildWorld(final MinecraftServer server, final int floor) {
        // film-setting: the whole film is at one time of day
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), "time set noon");
        // film-setting: the whole film is at one time of day
        server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
        server.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
        server.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, server);
        server.getGameRules().set(GameRules.LOCATOR_BAR, false, server);
        final ServerLevel level = server.overworld();
        buildCabin(level, new BlockPos(9, floor, -6), Blocks.OAK_LOG, Blocks.OAK_PLANKS);
        buildCabin(level, new BlockPos(17, floor, 8), Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS);
        level.setBlockAndUpdate(new BlockPos(3, floor - 1, 6), Blocks.AIR.defaultBlockState());
        // Marks the pit, so an arrival there is easy to recognise.
        for (BlockPos rock :
                BlockPos.betweenClosed(new BlockPos(0, floor, 5), new BlockPos(0, floor + 1, 7))) {
            level.setBlockAndUpdate(
                    rock,
                    (rock.getZ() == 6 ? Blocks.IRON_ORE : Blocks.COBBLESTONE).defaultBlockState());
        }
    }

    /** A hut with a doorway in the middle of each side. */
    private static void buildCabin(
            final ServerLevel level, final BlockPos corner, final Block log, final Block planks) {
        final int last = CABIN_SIZE - 1;
        for (int x = 0; x < CABIN_SIZE; x++) {
            for (int z = 0; z < CABIN_SIZE; z++) {
                final boolean edgeX = x == 0 || x == last;
                final boolean edgeZ = z == 0 || z == last;
                level.setBlockAndUpdate(corner.offset(x, CABIN_HEIGHT, z), log.defaultBlockState());
                level.setBlockAndUpdate(corner.offset(x, -1, z), planks.defaultBlockState());
                for (int y = 0; y < CABIN_HEIGHT; y++) {
                    final boolean doorway = y < 2 && (x == last / 2 || z == last / 2);
                    if (edgeX && edgeZ) {
                        level.setBlockAndUpdate(corner.offset(x, y, z), log.defaultBlockState());
                    } else if ((edgeX || edgeZ) && !doorway) {
                        level.setBlockAndUpdate(corner.offset(x, y, z), planks.defaultBlockState());
                    }
                }
            }
        }
        level.setBlockAndUpdate(
                corner.offset(last / 2, CABIN_HEIGHT - 1, last / 2),
                Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void film() {
        ClientGameTestStages.allowSettingForTake(
                this.context,
                "cameraType",
                "The player in third person, and what they do by hand in first person");
        this.context.runOnClient(
                client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        this.context.waitTicks(VIGNETTE_FADE_TICKS);
        // The client draws a section when it first comes into view, which no scene may wait for. It
        // drops the far row when the camera crosses into the next chunk, so this turn and
        // every scene keep the camera, four blocks behind the player, inside one chunk.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            this.onPlayers(
                    (player, friend) ->
                            place(player, this.at(8.0D, 8.0D), direction.toYRot(), 0.0F));
            this.context.waitTicks(SCENE_SETTLE_TICKS);
            ClientGameTestWaits.waitForWholeView(
                    this.context, RENDER_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        }
        final int maximumHomes = SimpleHomesConfig.maximumHomes();
        this.onPlayers(
                (player, friend) ->
                        player.level()
                                .getServer()
                                .getPlayerList()
                                .op(new NameAndId(player.getUUID(), player.getScoreboardName())));
        this.filmHomes();
        this.filmUnsafeHomes();
        this.filmSharing();
        try {
            this.filmLimit();
        } finally {
            this.server.runOnServer(
                    minecraftServer ->
                            minecraftServer
                                    .getCommands()
                                    .performPrefixedCommand(
                                            minecraftServer.createCommandSourceStack(),
                                            "simplehomes config maximum_homes " + maximumHomes));
        }
        this.context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void filmHomes() {
        this.scene(
                "nohome",
                "No home yet",
                "You have not set a home named base",
                null,
                (player, friend) -> {
                    look(player, this.field, this.unsafeSpot);
                    place(friend, this.at(14.5D, 14.5D), WEST, 0.0F);
                },
                () -> {
                    this.type("home base", "You do not have a home named 'base'.");
                    this.onPlayers(
                            (player, friend) -> assertNear(player, this.field, ARRIVAL_DISTANCE));
                });
        this.scene(
                "sethome",
                "Set a home",
                "/sethome base saves where you stand and look",
                "The home has to be away from the field that /home base is typed in",
                (player, friend) -> {
                    place(player, this.cabinSpot, NORTH, SCENE_PITCH);
                    place(friend, this.friendSpot, WEST, 0.0F);
                },
                () -> {
                    this.type("sethome base", "home 'base'.");
                });
        this.scene(
                "home",
                "Go home",
                "/home base takes you back from anywhere",
                "The field where /home base found no home, away from the home",
                (player, friend) -> {
                    look(player, this.field, this.unsafeSpot);
                    place(friend, this.at(14.5D, 14.5D), WEST, 0.0F);
                },
                () -> {
                    this.type("home base", "Teleported to home 'base'.");
                    this.onPlayers(
                            (player, friend) -> {
                                assertNear(player, this.cabinSpot, ARRIVAL_DISTANCE);
                                assertAtSavedHome(player, "base");
                            });
                });
    }

    private void filmUnsafeHomes() {
        this.scene(
                "pit",
                "Another home",
                "/sethome mine saves this pit as a second home",
                "A home is set where the player stands",
                (player, friend) -> {
                    place(player, this.unsafeSpot, WEST, SCENE_PITCH);
                    place(friend, this.at(14.5D, 14.5D), WEST, 0.0F);
                },
                () -> this.type("sethome mine", "home 'mine'."));
        this.closeUp(
                "lava",
                "Home in lava",
                "With lava in your home, you stay put",
                "The pit is seen and filled from beside it",
                new ItemStack(Items.LAVA_BUCKET),
                this.besidePit,
                this.pitWall,
                () -> {
                    this.fillPit(Blocks.LAVA);
                    this.type(
                            "home mine",
                            "Could not teleport to home 'mine' because it is in lava. Run the command again within");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(player, this.besidePit, ARRIVAL_DISTANCE));
                });
        this.closeUp(
                "anyway",
                "Go anyway",
                "The same command again takes you there anyway",
                null,
                new ItemStack(Items.BUCKET),
                this.besidePit,
                this.pitWall,
                () -> {
                    this.type("home mine", "Teleported to home 'mine'.");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(player, this.unsafeSpot, IN_LAVA_DISTANCE));
                });
        this.closeUp(
                "blocked",
                "Home filled in",
                "A block fills the spot, so you stay where you are",
                null,
                new ItemStack(Items.COBBLESTONE),
                this.besidePit,
                this.pitWall,
                () -> {
                    this.fillPit(Blocks.COBBLESTONE);
                    this.type(
                            "home mine",
                            "Could not teleport to home 'mine' because it is obstructed.");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(player, this.besidePit, ARRIVAL_DISTANCE));
                });
        final BlockPos pit = BlockPos.containing(this.unsafeSpot);
        this.closeUp(
                "safe",
                "Safe home",
                "With the spot cleared, /home takes you there",
                null,
                new ItemStack(Items.IRON_PICKAXE),
                this.besidePit,
                this.pitWall,
                () -> {
                    ClientGameTestPlayerActions.mine(this.context, pit);
                    this.type("home mine", "Teleported to home 'mine'.");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(player, this.unsafeSpot, ARRIVAL_DISTANCE));
                });
    }

    private void filmSharing() {
        this.scene(
                "notshared",
                "Home not shared",
                FRIEND + " has not shared their home with you",
                "The view shows the friend at the home",
                (player, friend) -> {
                    place(friend, this.friendSpot, EAST, SCENE_PITCH);
                    look(player, this.at(5.5D, 12.5D), this.friendSpot);
                },
                () -> {
                    this.friendRuns("sethome cabin");
                    this.type(
                            "homeof " + FRIEND + " cabin",
                            FRIEND + " has not shared home 'cabin' with you.");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(player, this.at(5.5D, 12.5D), ARRIVAL_DISTANCE));
                });
        this.scene(
                "homeof",
                "Visit a shared home",
                FRIEND + " shares it, and /homeof takes you there",
                null,
                (player, friend) -> {
                    look(player, this.at(5.5D, 12.5D), this.friendSpot);
                    place(friend, this.at(13.5D, 7.5D), WEST, 0.0F);
                },
                () -> {
                    this.friendRuns("sharehome cabin " + this.playerName);
                    this.type(
                            "homeof " + FRIEND + " cabin",
                            "Teleported to " + FRIEND + "'s home 'cabin'.");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(player, this.friendSpot, ARRIVAL_DISTANCE));
                });
        this.scene(
                "share",
                "Share a home",
                FRIEND + " can visit this home, but no others",
                "The view shows the player's own home, which the friend visits",
                (player, friend) -> {
                    look(player, this.at(5.5D, 8.5D), this.cabinSpot);
                    place(friend, this.at(12.5D, 8.5D), WEST, 0.0F);
                },
                () -> {
                    this.type("sharehome base " + FRIEND, "home access for 1 player.");
                    this.friendRuns("homeof " + this.playerName + " base");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(friend, this.cabinSpot, ARRIVAL_DISTANCE));
                });
        this.scene(
                "revoke",
                "Take access away",
                "/sharehome revoke closes your home to them",
                null,
                (player, friend) -> {
                    look(player, this.at(5.5D, 8.5D), this.cabinSpot);
                    place(friend, this.at(12.5D, 8.5D), WEST, 0.0F);
                },
                () -> {
                    this.type("sharehome revoke base " + FRIEND, "home access for 1 player.");
                    this.friendRuns("homeof " + this.playerName + " base");
                    this.onPlayers(
                            (player, friend) ->
                                    assertNear(friend, this.at(12.5D, 8.5D), ARRIVAL_DISTANCE));
                });
    }

    private void filmLimit() {
        this.scene(
                "limit",
                "Home limit",
                "At the limit, you can't set another home",
                "Beside the player's home, which the next scene moves here",
                (player, friend) -> {
                    place(player, this.at(8.5D, 2.5D), NORTH, SCENE_PITCH);
                    place(friend, this.friendSpot, WEST, 0.0F);
                },
                () -> {
                    this.type(
                            "simplehomes config maximum_homes " + OWN_HOMES,
                            "Maximum Homes is now " + OWN_HOMES + ".");
                    this.type("sethome attic", "You already have the maximum of " + OWN_HOMES);
                });
        this.scene(
                "update",
                "Move a home",
                "At the limit you can still move a home you have",
                null,
                (player, friend) -> {
                    place(player, this.at(8.5D, 2.5D), NORTH, SCENE_PITCH);
                },
                () -> {
                    this.type("sethome base", "home 'base'.");
                });
    }

    private void scene(
            final String name,
            final String title,
            final String subtitle,
            final @Nullable String whyElsewhere,
            final BiConsumer<ServerPlayer, ServerPlayer> setup,
            final Runnable play) {
        this.scene(
                CameraType.THIRD_PERSON_BACK,
                name,
                title,
                subtitle,
                whyElsewhere,
                setup,
                () -> {},
                play);
    }

    /**
     * One scene: puts everything in place off camera, then films {@code play} as one stage.
     *
     * @param whyElsewhere why the scene starts at another place or view than the one before it, or
     *     null when it starts at the same
     */
    private void scene(
            final CameraType camera,
            final String name,
            final String title,
            final String subtitle,
            final @Nullable String whyElsewhere,
            final BiConsumer<ServerPlayer, ServerPlayer> setup,
            final Runnable aim,
            final Runnable play) {
        this.onPlayers(
                (player, friend) -> {
                    player.clearFire();
                    player.setHealth(player.getMaxHealth());
                    player.getInventory().clearContent();
                    setup.accept(player, friend);
                });
        this.context.runOnClient(client -> client.options.setCameraType(camera));
        this.context.waitTicks(SCENE_SETTLE_TICKS);
        aim.run();
        ClientGameTestWaits.waitForWholeView(this.context, RENDER_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        ClientGameTestCommands.clearChat(this.context);

        final String id = "simplehomes." + name;
        ClientGameTestStages.markStage(id);
        if (whyElsewhere != null) {
            ClientGameTestStages.allowNewStart(this.context, whyElsewhere);
        }
        ClientGameTestRecorder.showStep(this.context, id, title, subtitle);
        play.run();
        ClientGameTestStages.endStage(this.context, id);
    }

    /** A scene in first person beside the pit, for what the player does by hand there. */
    private void closeUp(
            final String name,
            final String title,
            final String subtitle,
            final @Nullable String whyElsewhere,
            final ItemStack held,
            final Vec3 stand,
            final Vec3 aim,
            final Runnable play) {
        this.scene(
                CameraType.FIRST_PERSON,
                name,
                title,
                subtitle,
                whyElsewhere,
                (player, friend) -> {
                    player.getInventory().setItem(player.getInventory().getSelectedSlot(), held);
                    place(player, stand, WEST, SCENE_PITCH);
                    place(friend, this.at(14.5D, 14.5D), WEST, 0.0F);
                },
                () -> ClientGameTestPlayerActions.lookAt(this.context, aim),
                play);
    }

    /** Uses the held item on the pit's wall, which puts lava or a block in the pit. */
    private void fillPit(final Block expected) {
        final BlockPos pit = BlockPos.containing(this.unsafeSpot);
        ClientGameTestPlayerActions.requireLookingAtBlock(this.context, pit.north());
        ClientGameTestPlayerActions.click(this.context, options -> options.keyUse);
        this.context.waitFor(
                client -> client.level.getBlockState(pit).is(expected), RESULT_TIMEOUT_TICKS);
    }

    private void rest(final int ticks) {
        ClientGameTestStages.hold(this.context, ticks);
    }

    /** Types a command and fails unless the chat then holds {@code answer}. */
    private void type(final String command, final String answer) {
        ClientGameTestStages.hold(() -> ClientGameTestCommands.typeCommand(this.context, command));
        this.context.waitTicks(RESULT_TICKS);
        final List<String> chat = ClientGameTestCommands.chatLines(this.context);
        check(
                chat.stream().anyMatch(line -> line.contains(answer)),
                "/" + command + " must answer \"" + answer + "\", but the chat is " + chat);
    }

    /** The friend runs a command, which the player sees in the chat. */
    private void friendRuns(final String command) {
        this.rest(STEP_GAP_TICKS);
        this.onPlayers(
                (player, friend) ->
                        player.sendSystemMessage(
                                Component.literal("<")
                                        .append(
                                                Component.literal(FRIEND)
                                                        .withStyle(ChatFormatting.GOLD))
                                        .append("> /" + command)));
        this.rest(FRIEND_COMMAND_VISIBLE_TICKS);
        this.onPlayers(
                (player, friend) ->
                        friend.connection.handleChatCommand(
                                new ServerboundChatCommandPacket(command)));
        this.context.waitTicks(RESULT_TICKS);
    }

    private void onPlayers(final BiConsumer<ServerPlayer, ServerPlayer> action) {
        this.server.runOnServer(
                minecraftServer ->
                        action.accept(
                                player(minecraftServer, this.playerName),
                                player(minecraftServer, FRIEND)));
    }

    private Vec3 at(final double x, final double z) {
        return new Vec3(x, this.floor, z);
    }

    private static void place(
            final ServerPlayer player, final Vec3 position, final float yaw, final float pitch) {
        player.teleportTo(
                player.level(), position.x, position.y, position.z, Set.of(), yaw, pitch, true);
        player.setYHeadRot(yaw);
        player.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * Places a player looking just past {@code target}, which the camera then shows beside them.
     */
    private static void look(final ServerPlayer player, final Vec3 position, final Vec3 target) {
        final Vec3 towards = target.subtract(position);
        final float yaw = (float) Math.toDegrees(Math.atan2(towards.z, towards.x)) - 90.0F;
        place(player, position, yaw + ASIDE_YAW, SCENE_PITCH);
    }

    private static void assertNear(
            final ServerPlayer player, final Vec3 spot, final double distance) {
        check(
                player.position().distanceTo(spot) <= distance,
                player.getScoreboardName()
                        + " must be at "
                        + spot
                        + ", is at "
                        + player.position());
    }

    private static void assertAtSavedHome(final ServerPlayer player, final String name) {
        final HomeLocation home =
                HomeData.get(player.level().getServer())
                        .getHome(player.getUUID(), name)
                        .orElseThrow();
        check(
                player.level().dimension().identifier().equals(home.dimension())
                        && player.blockPosition()
                                .equals(BlockPos.containing(home.position().left().orElseThrow())),
                "/home must restore the saved dimension and block position");
    }

    private static ServerPlayer player(final MinecraftServer server, final String name) {
        final ServerPlayer player = server.getPlayerList().getPlayerByName(name);
        check(player != null, "Expected " + name + " to remain connected.");
        return player;
    }

    private static void check(final boolean condition, final String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
