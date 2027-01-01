package io.github.brainage04.simplehomes;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * A saved home. {@code position} is the exact position the player stood at, or, for a home saved by
 * a build that stored only the block the feet were in, that block.
 */
public record HomeLocation(
        Identifier dimension, Either<Vec3, BlockPos> position, float yaw, float pitch) {
    public static final Codec<HomeLocation> CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            Identifier.CODEC
                                                    .fieldOf("dimension")
                                                    .forGetter(HomeLocation::dimension),
                                            Codec.mapEither(
                                                            Vec3.CODEC.fieldOf("pos"),
                                                            BlockPos.CODEC.fieldOf("position"))
                                                    .forGetter(HomeLocation::position),
                                            Codec.FLOAT
                                                    .optionalFieldOf("yaw", 0.0F)
                                                    .forGetter(HomeLocation::yaw),
                                            Codec.FLOAT
                                                    .optionalFieldOf("pitch", 0.0F)
                                                    .forGetter(HomeLocation::pitch))
                                    .apply(instance, HomeLocation::new));

    public HomeLocation(
            final Identifier dimension, final Vec3 position, final float yaw, final float pitch) {
        this(dimension, Either.left(position), yaw, pitch);
    }

    public static HomeLocation from(final ServerPlayer player) {
        return new HomeLocation(
                player.level().dimension().identifier(),
                player.position(),
                player.getYRot(),
                player.getXRot());
    }
}
