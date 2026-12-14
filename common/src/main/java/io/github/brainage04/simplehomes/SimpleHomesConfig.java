package io.github.brainage04.simplehomes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import io.github.brainage04.brainagelib.storage.ConfigFile;
import java.nio.file.Path;

/**
 * The server-wide {@code simplehomes.json}. A file that fails to load keeps the values in effect
 * and is not overwritten; changes made meanwhile apply for the session only.
 */
public final class SimpleHomesConfig {
    public static final String FILE_NAME = "simplehomes.json";
    public static final String MAXIMUM_HOMES = "maximumHomes";
    public static final int DEFAULT_MAXIMUM_HOMES = 10;
    public static final int MINIMUM_MAXIMUM_HOMES = 1;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile ConfigFile<Settings> file;

    private SimpleHomesConfig() {}

    public static int maximumHomes() {
        return settings().maximumHomes;
    }

    /** Loads the file, creating it with the defaults when it is missing. */
    public static synchronized boolean initialize(final Path configDirectory) {
        file =
                ConfigFile.builder(
                                configDirectory.resolve(FILE_NAME),
                                GSON,
                                Settings.class,
                                new Settings(DEFAULT_MAXIMUM_HOMES))
                        .decoder(SimpleHomesConfig::decode)
                        .description("SimpleHomes configuration")
                        .logger(SimpleHomes.LOGGER)
                        .build();
        return !file.loadOrCreate().failed();
    }

    /** Re-reads the file. A file that fails to load keeps the values in effect. */
    public static boolean reload() {
        return file.reload();
    }

    /** Applies the limit at once and saves it; false when only the session has the change. */
    public static synchronized boolean setMaximumHomes(final int maximumHomes) {
        settings().maximumHomes = maximumHomes;
        return file.save();
    }

    private static Settings settings() {
        return file.value();
    }

    private static Settings decode(final JsonElement document) {
        if (!(document instanceof JsonObject root)
                || !(root.get(MAXIMUM_HOMES) instanceof JsonPrimitive value)) {
            throw new JsonParseException(MAXIMUM_HOMES + " must be a whole number");
        }
        final int configured;
        try {
            configured = value.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new JsonParseException(
                    MAXIMUM_HOMES
                            + " must be a whole number from "
                            + MINIMUM_MAXIMUM_HOMES
                            + " to "
                            + Integer.MAX_VALUE,
                    exception);
        }
        if (configured < MINIMUM_MAXIMUM_HOMES) {
            throw new JsonParseException(
                    MAXIMUM_HOMES + " must be at least " + MINIMUM_MAXIMUM_HOMES);
        }
        return new Settings(configured);
    }

    private static final class Settings {
        private volatile int maximumHomes;

        private Settings(final int maximumHomes) {
            this.maximumHomes = maximumHomes;
        }
    }
}
