package io.github.brainage04.simplehomes.forge;

import io.github.brainage04.simplehomes.SimpleHomes;
import net.minecraftforge.fml.common.Mod;

@Mod(SimpleHomes.MOD_ID)
public final class SimpleHomesForge {
    public SimpleHomesForge() {
        SimpleHomes.initialize();
    }
}
