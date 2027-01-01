package io.github.brainage04.simplehomes;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.GalleryCamp;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** Takes the four store pictures of SimpleHomes. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class SimpleHomesGallery implements FabricClientGameTest {
    // The places are picked for the clearing-frozen-peak-ring world in gallery-worlds.json.
    private static final GalleryView MESA = new GalleryView(-6895.5D, 87.0D, 3000.5D, 0.0F, 10.0F);
    private static final GalleryView CABIN = new GalleryView(512.5D, 71.0D, 920.5D, 180.0F, 10.0F);
    private static final GalleryView FARM = new GalleryView(-15.5D, 120.0D, -294.5D, 90.0F, 10.0F);
    private static final GalleryView LAVA_LAKE =
            new GalleryView(-11806.5D, 63.0D, 7705.5D, 134.25513F, 12.65327F);
    private static final GalleryView IN_LAVA =
            new GalleryView(-11810.5D, 62.0D, 7698.5D, 0.0F, 0.0F);

    private static final int ITEM_NAME_TICKS = 45;
    private static final int ARRIVAL_TICKS = 4;

    private NaturalGallery gallery;

    @Override
    public void runTest(final ClientGameTestContext context) {
        NaturalGallery.run(context, Difficulty.PEACEFUL, _ -> FARM, this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        if (this.gallery.wants("01-set-a-home")) {
            this.gallery.onServer(
                    viewer -> GalleryCamp.build(viewer.level(), MESA, DyeColor.ORANGE));
            this.command(
                    "01-set-a-home",
                    MESA,
                    MESA,
                    kit(Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD, 12),
                    "sethome mesa",
                    "Created home 'mesa'.");
        }
        if (this.gallery.wants("02-teleport-home")) {
            this.gallery.onServer(
                    viewer -> {
                        GalleryCamp.build(viewer.level(), CABIN, DyeColor.RED);
                        CABIN.place(viewer);
                        run(viewer, "sethome cabin");
                    });
            this.teleport(
                    "02-teleport-home",
                    CABIN,
                    kit(Items.IRON_BOOTS, Items.IRON_SWORD, 21),
                    "home cabin",
                    "Teleported to home 'cabin'.");
        }
        if (this.gallery.wants("03-visit-a-shared-home")) {
            this.visitFriend();
        }
        if (this.gallery.wants("04-unsafe-home-refused")) {
            this.gallery.onServer(
                    viewer -> {
                        IN_LAVA.place(viewer);
                        run(viewer, "sethome desert");
                    });
            this.command(
                    "04-unsafe-home-refused",
                    LAVA_LAKE,
                    LAVA_LAKE,
                    kit(Items.IRON_BOOTS, Items.IRON_SWORD, 9),
                    "home desert",
                    "Could not teleport to home 'desert' because it is in lava.");
        }
    }

    private void visitFriend() {
        final ServerPlayer friend = this.join("GodsBoomm");
        this.gallery.onServer(
                viewer -> {
                    GalleryCamp.build(viewer.level(), FARM, DyeColor.BLUE);
                    FARM.place(friend);
                    run(friend, "sethome farm");
                    run(friend, "sharehome farm " + viewer.getScoreboardName());
                    friendKit(Items.DIAMOND_AXE).equip(friend);
                    final GalleryView spot = FARM.movedTo(FARM.at(3.0D, 1.5D, 0.0D));
                    new GalleryView(
                                    spot.position(),
                                    GalleryView.yawTowards(spot.position(), FARM.position()),
                                    0.0F)
                            .place(friend);
                });
        this.teleport(
                "03-visit-a-shared-home",
                FARM,
                kit(Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD, 28),
                "homeof " + friend.getScoreboardName() + " farm",
                "Teleported to " + friend.getScoreboardName() + "'s home 'farm'.");
        this.gallery.dismissBots();
    }

    /** The viewer types the command a few steps from where it takes them. */
    private void teleport(
            final String picture,
            final GalleryView destination,
            final GalleryKit kit,
            final String command,
            final String reply) {
        final GalleryView start = destination.movedTo(destination.at(-1.0D, 2.0D, 0.0D));
        this.command(picture, start, destination, kit, command, reply);
    }

    private void command(
            final String picture,
            final GalleryView start,
            final GalleryView end,
            final GalleryKit kit,
            final String command,
            final String reply) {
        this.gallery.onServer(
                viewer -> {
                    kit.equip(viewer);
                    start.place(viewer);
                });
        this.gallery.look(start, CameraType.THIRD_PERSON_BACK);
        this.gallery.waitForHands();
        this.gallery.settle();
        this.gallery.context().waitTicks(ITEM_NAME_TICKS);
        ClientGameTestCommands.clearChat(this.gallery.context());
        ClientGameTestCommands.runCommand(this.gallery.context(), command);
        ClientGameTestCommands.awaitChat(this.gallery.context(), reply);
        this.gallery.look(end, CameraType.THIRD_PERSON_BACK);
        this.gallery.requireViewer(end);
        this.gallery.context().waitTicks(ARRIVAL_TICKS);
        this.gallery.capture(picture);
    }

    private ServerPlayer join(final String name) {
        return this.gallery.join(List.of(this.gallery.roster().friend(name))).getFirst().player();
    }

    private static void run(final ServerPlayer player, final String command) {
        player.level()
                .getServer()
                .getCommands()
                .performPrefixedCommand(player.createCommandSourceStack(), command);
    }

    private static GalleryKit kit(final ItemLike boots, final Item sword, final int level) {
        return GalleryKit.wearing(
                        Items.DIAMOND_HELMET, Items.IRON_CHESTPLATE, Items.DIAMOND_LEGGINGS, boots)
                .offhand(Items.SHIELD)
                .hotbar(
                        new ItemStack(sword),
                        new ItemStack(Items.IRON_AXE),
                        new ItemStack(Items.BOW),
                        new ItemStack(Items.DIAMOND_PICKAXE),
                        new ItemStack(Items.COOKED_BEEF, 23),
                        new ItemStack(Items.GOLDEN_APPLE, 3),
                        new ItemStack(Items.TORCH, 41),
                        new ItemStack(Items.OAK_PLANKS, 58),
                        new ItemStack(Items.WATER_BUCKET))
                .vitals(18.0F, 17, level, 0.45F, 0.0F);
    }

    private static GalleryKit friendKit(final Item held) {
        return GalleryKit.wearing(
                        Items.IRON_HELMET,
                        Items.DIAMOND_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.IRON_BOOTS)
                .holding(held);
    }
}
