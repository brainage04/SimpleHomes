package io.github.brainage04.simplehomes;

import io.github.brainage04.brainagelib.teleport.SafeTeleport;
import io.github.brainage04.brainagelib.teleport.TeleportTarget;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class HomeTeleportService {
    private HomeTeleportService() {}

    public static int teleport(
            final ServerPlayer player, final HomeLocation home, final String label) {
        final ServerLevel level =
                player.level()
                        .getServer()
                        .getLevel(ResourceKey.create(Registries.DIMENSION, home.dimension()));
        if (level == null) {
            SimpleHomes.FEEDBACK.error(player, "The dimension for %s is unavailable.", label);
            return 0;
        }
        return SafeTeleport.teleport(
                SimpleHomes.FEEDBACK,
                player,
                new TeleportTarget(level, home.position(), home.yaw(), home.pitch()),
                label,
                SimpleHomesConfig.resetFall());
    }
}
