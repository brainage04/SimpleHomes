package io.github.brainage04.simplehomes.neoforge;

import io.github.brainage04.simplehomes.SimpleHomes;
import net.neoforged.fml.common.Mod;

@Mod(SimpleHomes.MOD_ID)
public final class SimpleHomesNeoForge {
    public SimpleHomesNeoForge() {
        SimpleHomes.initialize();
    }
}
