package io.github.brainage04.simplehomes;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Runs the showcase film, which checks every answer and every arrival it shows. */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class SimpleHomesClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        SimpleHomesShowcase.run(context);
    }
}
