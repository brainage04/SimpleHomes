package io.github.brainage04.simplehomes;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.github.brainage04.brainagelib.command.CachedPlayerArgument;
import io.github.brainage04.brainagelib.help.HelpPage;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.CachedUserNameToIdResolver;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserNameToIdResolver;

public final class HomeCommandRegistration {
    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    /** The word /sharehome uses for taking access away, so it cannot also be a home name. */
    private static final String RESERVED_NAME = "revoke";

    private HomeCommandRegistration() {}

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("sethome")
                        .then(
                                argument("name", StringArgumentType.word())
                                        .executes(HomeCommandRegistration::setHome)));
        dispatcher.register(
                literal("home")
                        .then(ownHomeName().executes(HomeCommandRegistration::teleportHome)));
        dispatcher.register(
                literal("homeof")
                        .then(
                                argument("player", GameProfileArgument.gameProfile())
                                        .then(
                                                argument("name", StringArgumentType.word())
                                                        .executes(
                                                                HomeCommandRegistration
                                                                        ::teleportOtherHome))));
        dispatcher.register(
                literal("sharehome")
                        .then(
                                literal("revoke")
                                        .then(
                                                ownHomeName()
                                                        .then(
                                                                argument(
                                                                                "players",
                                                                                GameProfileArgument
                                                                                        .gameProfile())
                                                                        .suggests(
                                                                                HomeCommandRegistration
                                                                                        ::suggestGuests)
                                                                        .executes(
                                                                                context ->
                                                                                        changeAccess(
                                                                                                context,
                                                                                                false)))))
                        .then(
                                ownHomeName()
                                        .then(
                                                argument("players", EntityArgument.players())
                                                        .executes(
                                                                context ->
                                                                        changeAccess(
                                                                                context, true)))));
        final HelpPage help =
                HelpPage.create(SimpleHomes.FEEDBACK, "simplehomes")
                        .command(
                                "/sethome <name>",
                                "create or move a home",
                                "The home is where you stand.")
                        .command("/home <name>", "teleport to one of your homes")
                        .command(
                                "/sharehome <name> <players>",
                                "let players use a home",
                                "You can name offline players the server remembers. They use /homeof.")
                        .command("/sharehome revoke <name> <players>", "take access away")
                        .command("/homeof <player> <name>", "teleport to a home shared with you")
                        .operatorCommand(
                                "/simplehomes config [reload]",
                                "show or re-read the settings",
                                "status shows them too, and reload reads simplehomes.json again.")
                        .operatorCommand(
                                "/simplehomes config maximum_homes [count]",
                                "set the limit",
                                "How many homes each player can have. Without a number or with status it shows the limit.")
                        .operatorCommand(
                                "/simplehomes config reset_fall",
                                "clear falls on arrival",
                                "Use disable to keep a fall, enable to clear it, or toggle to switch.");
        dispatcher.register(
                literal(SimpleHomes.MOD_ID)
                        .executes(context -> showHelp(context.getSource(), help))
                        .then(
                                literal("help")
                                        .executes(context -> showHelp(context.getSource(), help)))
                        .then(SimpleHomesConfig.command()));
    }

    private static int showHelp(final CommandSourceStack source, final HelpPage help) {
        return SimpleHomes.FEEDBACK.rows(
                source, help.rows(source).text("You can have up to %s.".formatted(homeLimit())));
    }

    private static String homeLimit() {
        final int homes = SimpleHomesConfig.maximumHomes();
        return homes + (homes == 1 ? " home" : " homes");
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> ownHomeName() {
        return argument("name", StringArgumentType.word())
                .suggests(HomeCommandRegistration::suggestOwnHomes);
    }

    private static int setHome(final CommandContext<CommandSourceStack> context) {
        final ServerPlayer player = SimpleHomes.FEEDBACK.requirePlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        final String name = normalizedName(StringArgumentType.getString(context, "name"), player);
        if (name == null) {
            return 0;
        }
        if (name.equals(RESERVED_NAME)) {
            SimpleHomes.FEEDBACK.error(
                    player,
                    "The name '%s' is reserved by /sharehome %s. Choose another name.",
                    RESERVED_NAME,
                    RESERVED_NAME);
            return 0;
        }
        final HomeData.EnumSetResult result =
                HomeData.get(context.getSource().getServer())
                        .setHome(
                                player.getUUID(),
                                name,
                                HomeLocation.from(player),
                                SimpleHomesConfig.maximumHomes());
        if (result == HomeData.EnumSetResult.LIMIT_REACHED) {
            SimpleHomes.FEEDBACK.error(player, "You already have the maximum of %s.", homeLimit());
            return 0;
        }
        final String action = result == HomeData.EnumSetResult.CREATED ? "Created" : "Updated";
        SimpleHomes.FEEDBACK.success(player, "%s home '%s'.", action, name);
        return 1;
    }

    private static int teleportHome(final CommandContext<CommandSourceStack> context) {
        final ServerPlayer player = SimpleHomes.FEEDBACK.requirePlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        final String name = normalizedName(StringArgumentType.getString(context, "name"), player);
        if (name == null) {
            return 0;
        }
        final HomeLocation home =
                HomeData.get(context.getSource().getServer())
                        .getHome(player.getUUID(), name)
                        .orElse(null);
        if (home == null) {
            SimpleHomes.FEEDBACK.error(player, "You do not have a home named '%s'.", name);
            return 0;
        }
        return HomeTeleportService.teleport(player, home, "home '" + name + "'");
    }

    private static int teleportOtherHome(final CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer guest = SimpleHomes.FEEDBACK.requirePlayer(context.getSource());
        if (guest == null) {
            return 0;
        }
        final String name = normalizedName(StringArgumentType.getString(context, "name"), guest);
        if (name == null) {
            return 0;
        }
        final HomeData data = HomeData.get(context.getSource().getServer());
        final Collection<NameAndId> owners =
                CachedPlayerArgument.resolve(
                        context, "player", data.ownersAllowing(name, guest.getUUID()));
        if (owners.size() > 1) {
            SimpleHomes.FEEDBACK.error(guest, "Select exactly one home owner.");
            return 0;
        }
        final NameAndId owner = owners.isEmpty() ? null : owners.iterator().next();
        if (owner == null || !data.allows(owner.id(), name, guest.getUUID())) {
            final String ownerName =
                    owner == null ? CachedPlayerArgument.typed(context, "player") : owner.name();
            SimpleHomes.FEEDBACK.error(
                    guest, "%s has not shared home '%s' with you.", ownerName, name);
            return 0;
        }
        final HomeLocation home = data.getHome(owner.id(), name).orElse(null);
        if (home == null) {
            SimpleHomes.FEEDBACK.error(
                    guest, "%s does not have a home named '%s'.", owner.name(), name);
            return 0;
        }
        return HomeTeleportService.teleport(guest, home, owner.name() + "'s home '" + name + "'");
    }

    private static int changeAccess(
            final CommandContext<CommandSourceStack> context, final boolean grant)
            throws CommandSyntaxException {
        final ServerPlayer owner = SimpleHomes.FEEDBACK.requirePlayer(context.getSource());
        if (owner == null) {
            return 0;
        }
        final String name = normalizedName(StringArgumentType.getString(context, "name"), owner);
        if (name == null) {
            return 0;
        }
        final HomeData data = HomeData.get(context.getSource().getServer());
        final Collection<NameAndId> players =
                grant
                        ? grantPlayers(context)
                        : CachedPlayerArgument.resolve(
                                context, "players", data.guests(owner.getUUID(), name));
        if (grant && players.isEmpty()) {
            SimpleHomes.FEEDBACK.error(
                    owner,
                    "The server does not remember %s. They need to join before you can share.",
                    CachedPlayerArgument.typed(context, "players"));
            return 0;
        }
        final List<UUID> guests = players.stream().map(NameAndId::id).toList();
        final int changed =
                grant
                        ? data.grant(owner.getUUID(), name, guests)
                        : data.revoke(owner.getUUID(), name, guests);
        if (changed < 0) {
            SimpleHomes.FEEDBACK.error(owner, "You do not have a home named '%s'.", name);
            return 0;
        }
        final String verb = grant ? "Granted" : "Revoked";
        if (changed == 0) {
            SimpleHomes.FEEDBACK.neutral(owner, "%s home access for 0 players.", verb);
        } else {
            SimpleHomes.FEEDBACK.success(
                    owner,
                    "%s home access for %d %s.",
                    verb,
                    changed,
                    changed == 1 ? "player" : "players");
        }
        return changed;
    }

    private static List<NameAndId> grantPlayers(final CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final EntitySelector selector = context.getArgument("players", EntitySelector.class);
        final List<ServerPlayer> online = selector.findPlayers(context.getSource());
        if (!online.isEmpty()) {
            return online.stream().map(ServerPlayer::nameAndId).toList();
        }
        if (selector.usesSelector()) {
            throw EntityArgument.NO_PLAYERS_FOUND.create();
        }
        return offlineGuest(
                context.getSource().getServer().services().nameToIdCache(),
                CachedPlayerArgument.typed(context, "players"));
    }

    static List<NameAndId> offlineGuest(final UserNameToIdResolver names, final String name) {
        // get(String) asks Mojang on a cache miss (CachedUserNameToIdResolver.java:118).
        final NameAndId profile;
        if (names instanceof CachedUserNameToIdResolver cache) {
            final CachedUserNameToIdResolver.GameProfileInfo entry =
                    cache.profilesByName.get(name.toLowerCase(Locale.ROOT));
            profile = entry == null ? null : entry.nameAndId();
        } else {
            profile = names.get(name).orElse(null);
        }
        return profile == null
                ? List.of()
                : names
                        .get(profile.id())
                        .filter(player -> player.name().equalsIgnoreCase(name))
                        .stream()
                        .toList();
    }

    // A completion request from a source that is not a player gets no suggestions and no message:
    // requirePlayer would answer a Tab press with chat.
    private static CompletableFuture<Suggestions> suggestOwnHomes(
            final CommandContext<CommandSourceStack> context, final SuggestionsBuilder builder) {
        final ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return Suggestions.empty();
        }
        return SharedSuggestionProvider.suggest(
                HomeData.get(context.getSource().getServer()).homeNames(player.getUUID()), builder);
    }

    private static CompletableFuture<Suggestions> suggestGuests(
            final CommandContext<CommandSourceStack> context, final SuggestionsBuilder builder) {
        final ServerPlayer owner = context.getSource().getPlayer();
        if (owner == null) {
            return Suggestions.empty();
        }
        final String name = StringArgumentType.getString(context, "name").toLowerCase(Locale.ROOT);
        return CachedPlayerArgument.suggest(
                context,
                builder,
                HomeData.get(context.getSource().getServer()).guests(owner.getUUID(), name));
    }

    private static String normalizedName(final String rawName, final ServerPlayer player) {
        final String name = rawName.toLowerCase(Locale.ROOT);
        if (VALID_NAME.matcher(name).matches()) {
            return name;
        }
        SimpleHomes.FEEDBACK.error(
                player,
                "Home names must be 1-32 characters using letters, numbers, underscores, or hyphens.");
        return null;
    }
}
