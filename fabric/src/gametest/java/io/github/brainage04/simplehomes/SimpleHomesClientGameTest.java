package io.github.brainage04.simplehomes;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;

/** Runs the showcase film, which checks every answer and every arrival it shows. */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class SimpleHomesClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        SimpleHomesShowcase.run(
                context,
                owner -> {
                    final MinecraftServer server = owner.level().getServer();
                    final NameAndId guest = NameAndId.createOffline("Maple");
                    server.services().nameToIdCache().add(guest);
                    server.getCommands()
                            .performPrefixedCommand(
                                    owner.createCommandSourceStack(), "sharehome cabin MAPLE");
                    if (!HomeData.get(server)
                            .guests(owner.getUUID(), "cabin")
                            .contains(guest.id())) {
                        throw new AssertionError("An uppercase name must find the offline guest");
                    }
                });
    }
}
