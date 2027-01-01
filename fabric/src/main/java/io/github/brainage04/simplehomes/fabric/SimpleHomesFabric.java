package io.github.brainage04.simplehomes.fabric;

import io.github.brainage04.simplehomes.SimpleHomes;
import net.fabricmc.api.ModInitializer;

public final class SimpleHomesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        SimpleHomes.initialize();
    }
}
