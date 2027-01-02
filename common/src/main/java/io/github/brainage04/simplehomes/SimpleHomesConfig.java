package io.github.brainage04.simplehomes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.annotations.SerializedName;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.brainage04.brainagelib.command.ConfigCommand;
import io.github.brainage04.brainagelib.storage.ConfigFile;
import java.nio.file.Path;
import net.minecraft.commands.CommandSourceStack;

/** A file that cannot be loaded leaves the values in effect in place and is kept. */
public final class SimpleHomesConfig {
    private static final String FILE_NAME = "simplehomes.json";
    private static final String MAXIMUM_HOMES_KEY = "maximum_homes";
    private static final String RESET_FALL_KEY = "reset_fall";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int DEFAULT_MAXIMUM_HOMES = 10;
    private static ConfigFile<Settings> file;

    private SimpleHomesConfig() {}

    public static int maximumHomes() {
        return file.value().maximumHomes;
    }

    static boolean resetFall() {
        return file.value().resetFall;
    }

    public static void load(final Path configDirectory) {
        file =
                ConfigFile.builder(
                                configDirectory.resolve(FILE_NAME),
                                GSON,
                                Settings.class,
                                new Settings(DEFAULT_MAXIMUM_HOMES, true))
                        .decoder(SimpleHomesConfig::decode)
                        .description("SimpleHomes configuration")
                        .logger(SimpleHomes.LOGGER)
                        .build();
        file.loadOrCreate();
    }

    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return ConfigCommand.create(
                        SimpleHomes.FEEDBACK, SimpleHomes.MOD_ID, SimpleHomes.class, file)
                .wholeNumber(
                        MAXIMUM_HOMES_KEY,
                        1,
                        SimpleHomesConfig::maximumHomes,
                        count -> file.value().maximumHomes = count)
                .toggle(
                        RESET_FALL_KEY,
                        SimpleHomesConfig::resetFall,
                        enabled -> file.value().resetFall = enabled)
                .node();
    }

    private static Settings decode(final JsonElement document) {
        if (!(document instanceof JsonObject root)
                || !(root.get(MAXIMUM_HOMES_KEY) instanceof JsonPrimitive value)
                || !value.isNumber()) {
            throw new JsonParseException(MAXIMUM_HOMES_KEY + " must be a whole number");
        }
        final int configured;
        try {
            configured = value.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new JsonParseException(
                    MAXIMUM_HOMES_KEY + " must be a whole number from 1 to " + Integer.MAX_VALUE,
                    exception);
        }
        if (configured < 1) {
            throw new JsonParseException(MAXIMUM_HOMES_KEY + " must be at least 1");
        }
        return new Settings(configured, ConfigFile.readBoolean(root, RESET_FALL_KEY, true));
    }

    private static final class Settings {
        @SerializedName(MAXIMUM_HOMES_KEY)
        private volatile int maximumHomes;

        @SerializedName(RESET_FALL_KEY)
        private volatile boolean resetFall;

        private Settings(final int maximumHomes, final boolean resetFall) {
            this.maximumHomes = maximumHomes;
            this.resetFall = resetFall;
        }
    }
}
