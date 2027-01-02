package io.github.brainage04.simplehomes.forge;

import io.github.brainage04.simplehomes.SimpleHomes;
import io.github.brainage04.simplehomes.SimpleHomesGameTests;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = SimpleHomes.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SimpleHomesForgeGameTestRegistration {
    private SimpleHomesForgeGameTestRegistration() {}

    @SubscribeEvent
    public static void registerTestFunctions(final RegisterEvent event) {
        register(
                event,
                "commands_normalize_names_and_enforce_limits",
                SimpleHomesGameTests::commandsNormalizeNamesAndEnforceLimits);
        register(
                event,
                "the_config_command_changes_the_home_limit",
                SimpleHomesGameTests::theConfigCommandChangesTheHomeLimit);
        register(
                event,
                "sharing_commands_enforce_and_revoke_access",
                SimpleHomesGameTests::sharingCommandsEnforceAndRevokeAccess);
        register(
                event,
                "teleports_across_dimensions_and_rejects_missing_dimensions",
                SimpleHomesGameTests::teleportsAcrossDimensionsAndRejectsMissingDimensions);
        register(
                event,
                "rejected_teleport_does_not_report_success",
                SimpleHomesGameTests::rejectedTeleportDoesNotReportSuccess);
        register(
                event,
                "every_command_answers_in_the_shared_style",
                SimpleHomesGameTests::everyCommandAnswersInTheSharedStyle);
        register(
                event,
                "messages_use_mod_feedback_and_help_is_registered",
                SimpleHomesGameTests::messagesUseModFeedbackAndHelpIsRegistered);
        register(
                event,
                "homes_land_where_the_player_stood",
                SimpleHomesGameTests::homesLandWhereThePlayerStood);
        register(
                event,
                "obstructed_homes_fail_without_moving_the_player",
                SimpleHomesGameTests::obstructedHomesFailWithoutMovingThePlayer);
        register(
                event,
                "homeof_finds_owners_without_asking_mojang",
                SimpleHomesGameTests::homeofFindsOwnersWithoutAskingMojang);
        register(
                event,
                "player_only_commands_answer_non_players_through_mod_feedback",
                SimpleHomesGameTests::playerOnlyCommandsAnswerNonPlayersThroughModFeedback);
        register(
                event,
                "commands_click_for_the_player_through_mod_feedback",
                SimpleHomesGameTests::commandsClickForThePlayerThroughModFeedback);
        register(
                event,
                "revoke_is_refused_as_a_new_home_name",
                SimpleHomesGameTests::revokeIsRefusedAsANewHomeName);
        register(
                event,
                "a_home_saved_under_the_reserved_name_stays_usable",
                SimpleHomesGameTests::aHomeSavedUnderTheReservedNameStaysUsable);
        register(
                event,
                "sharehome_revoke_suggests_home_names_before_anything_is_typed",
                SimpleHomesGameTests::sharehomeRevokeSuggestsHomeNamesBeforeAnythingIsTyped);
        register(
                event,
                "homes_in_unloaded_chunks_teleport_after_loading_them",
                SimpleHomesGameTests::homesInUnloadedChunksTeleportAfterLoadingThem);
        register(
                event,
                "an_old_block_only_home_in_an_unloaded_chunk_lands_on_its_block",
                SimpleHomesGameTests::anOldBlockOnlyHomeInAnUnloadedChunkLandsOnItsBlock);
        register(
                event,
                "home_commands_check_drops_and_reset_falls",
                SimpleHomesGameTests::homeCommandsCheckDropsAndResetFalls);
        register(
                event,
                "owners_revoke_guests_who_are_offline",
                SimpleHomesGameTests::ownersRevokeGuestsWhoAreOffline);
        register(
                event,
                "homeof_refuses_two_owners_with_the_same_name",
                SimpleHomesGameTests::homeofRefusesTwoOwnersWithTheSameName);
    }

    private static void register(
            final RegisterEvent event, final String id, final Consumer<GameTestHelper> test) {
        event.register(BuiltInRegistries.TEST_FUNCTION.key(), SimpleHomes.of(id), () -> test);
    }
}
