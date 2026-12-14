package io.github.brainage04.simplehomes;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** The operator-only {@code /simplehomes config} commands. */
final class SimpleHomesConfigCommand {
    private static final String STATUS = "status";

    private SimpleHomesConfigCommand() {}

    static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("simplehomes")
                        .then(
                                literal("config")
                                        .requires(
                                                Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                        .executes(context -> showAll(context.getSource()))
                                        .then(
                                                literal(STATUS)
                                                        .executes(
                                                                context ->
                                                                        showAll(
                                                                                context
                                                                                        .getSource())))
                                        .then(
                                                literal("reload")
                                                        .executes(
                                                                context ->
                                                                        reload(
                                                                                context
                                                                                        .getSource())))
                                        .then(maximumHomes())));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> maximumHomes() {
        return literal(SimpleHomesConfig.MAXIMUM_HOMES)
                .executes(context -> showMaximumHomes(context.getSource()))
                .then(
                        literal(STATUS)
                                .executes(context -> showMaximumHomes(context.getSource())))
                .then(
                        argument(
                                        "count",
                                        IntegerArgumentType.integer(
                                                SimpleHomesConfig.MINIMUM_MAXIMUM_HOMES))
                                .executes(
                                        context ->
                                                setMaximumHomes(
                                                        context.getSource(),
                                                        IntegerArgumentType.getInteger(
                                                                context, "count"))));
    }

    private static int showAll(final CommandSourceStack source) {
        return SimpleHomes.FEEDBACK.neutral(
                source,
                "%s is %d.",
                SimpleHomesConfig.MAXIMUM_HOMES,
                SimpleHomesConfig.maximumHomes());
    }

    private static int showMaximumHomes(final CommandSourceStack source) {
        return SimpleHomes.FEEDBACK.neutral(
                source,
                "%s is %d (a whole number from %d to %d).",
                SimpleHomesConfig.MAXIMUM_HOMES,
                SimpleHomesConfig.maximumHomes(),
                SimpleHomesConfig.MINIMUM_MAXIMUM_HOMES,
                Integer.MAX_VALUE);
    }

    private static int setMaximumHomes(final CommandSourceStack source, final int count) {
        if (!SimpleHomesConfig.setMaximumHomes(count)) {
            return SimpleHomes.FEEDBACK.failure(
                    source,
                    "%s is %d for this session, but %s could not be saved.",
                    SimpleHomesConfig.MAXIMUM_HOMES,
                    count,
                    SimpleHomesConfig.FILE_NAME);
        }
        return SimpleHomes.FEEDBACK.success(
                source,
                "%s is now %d.", true, SimpleHomesConfig.MAXIMUM_HOMES, count);
    }

    private static int reload(final CommandSourceStack source) {
        if (!SimpleHomesConfig.reload()) {
            return SimpleHomes.FEEDBACK.failure(
                    source,
                    "Could not reload %s; the current settings were kept.",
                    SimpleHomesConfig.FILE_NAME);
        }
        return SimpleHomes.FEEDBACK.success(
                source,
                "Reloaded %s. %s is %d.",
                false,
                SimpleHomesConfig.FILE_NAME,
                SimpleHomesConfig.MAXIMUM_HOMES,
                SimpleHomesConfig.maximumHomes());
    }
}
