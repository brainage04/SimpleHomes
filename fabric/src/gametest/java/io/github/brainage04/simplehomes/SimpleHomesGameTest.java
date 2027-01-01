package io.github.brainage04.simplehomes;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class SimpleHomesGameTest {
    @GameTest
    public void commandsNormalizeNamesAndEnforceLimits(final GameTestHelper helper) {
        SimpleHomesGameTests.commandsNormalizeNamesAndEnforceLimits(helper);
    }

    @GameTest
    public void sharingCommandsEnforceAndRevokeAccess(final GameTestHelper helper) {
        SimpleHomesGameTests.sharingCommandsEnforceAndRevokeAccess(helper);
    }

    @GameTest
    public void teleportsAcrossDimensionsAndRejectsMissingDimensions(final GameTestHelper helper) {
        SimpleHomesGameTests.teleportsAcrossDimensionsAndRejectsMissingDimensions(helper);
    }

    @GameTest
    public void theConfigCommandChangesTheHomeLimit(final GameTestHelper helper) {
        SimpleHomesGameTests.theConfigCommandChangesTheHomeLimit(helper);
    }

    @GameTest
    public void rejectedTeleportDoesNotReportSuccess(final GameTestHelper helper) {
        SimpleHomesGameTests.rejectedTeleportDoesNotReportSuccess(helper);
    }

    @GameTest
    public void everyCommandAnswersInTheSharedStyle(final GameTestHelper helper) {
        SimpleHomesGameTests.everyCommandAnswersInTheSharedStyle(helper);
    }

    @GameTest
    public void messagesUseModFeedbackAndHelpIsRegistered(final GameTestHelper helper) {
        SimpleHomesGameTests.messagesUseModFeedbackAndHelpIsRegistered(helper);
    }

    @GameTest
    public void homesLandWhereThePlayerStood(final GameTestHelper helper) {
        SimpleHomesGameTests.homesLandWhereThePlayerStood(helper);
    }

    @GameTest
    public void obstructedHomesFailWithoutMovingThePlayer(final GameTestHelper helper) {
        SimpleHomesGameTests.obstructedHomesFailWithoutMovingThePlayer(helper);
    }

    @GameTest
    public void homeofFindsOwnersWithoutAskingMojang(final GameTestHelper helper) {
        SimpleHomesGameTests.homeofFindsOwnersWithoutAskingMojang(helper);
    }

    @GameTest
    public void homeCommandsCheckDropsAndResetFalls(final GameTestHelper helper) {
        SimpleHomesGameTests.homeCommandsCheckDropsAndResetFalls(helper);
    }

    @GameTest
    public void ownersRevokeGuestsWhoAreOffline(final GameTestHelper helper) {
        SimpleHomesGameTests.ownersRevokeGuestsWhoAreOffline(helper);
    }

    @GameTest
    public void homeofRefusesTwoOwnersWithTheSameName(final GameTestHelper helper) {
        SimpleHomesGameTests.homeofRefusesTwoOwnersWithTheSameName(helper);
    }

    @GameTest
    public void playerOnlyCommandsAnswerNonPlayersThroughModFeedback(final GameTestHelper helper) {
        SimpleHomesGameTests.playerOnlyCommandsAnswerNonPlayersThroughModFeedback(helper);
    }

    @GameTest
    public void commandsClickForThePlayerThroughModFeedback(final GameTestHelper helper) {
        SimpleHomesGameTests.commandsClickForThePlayerThroughModFeedback(helper);
    }

    @GameTest
    public void revokeIsRefusedAsANewHomeName(final GameTestHelper helper) {
        SimpleHomesGameTests.revokeIsRefusedAsANewHomeName(helper);
    }

    @GameTest
    public void aHomeSavedUnderTheReservedNameStaysUsable(final GameTestHelper helper) {
        SimpleHomesGameTests.aHomeSavedUnderTheReservedNameStaysUsable(helper);
    }

    @GameTest
    public void sharehomeRevokeSuggestsHomeNamesBeforeAnythingIsTyped(final GameTestHelper helper) {
        SimpleHomesGameTests.sharehomeRevokeSuggestsHomeNamesBeforeAnythingIsTyped(helper);
    }

    // The GameTest server ticks as fast as it can, so a tick budget cannot bound a wait for a chunk
    // load (20000 ticks took 3 s on one host and 90 s on another, 14 Nov 2026). These tests check
    // 2 min of wall time themselves, and the budget is only a backstop above that.
    @GameTest(maxTicks = 1000000)
    public void homesInUnloadedChunksTeleportAfterLoadingThem(final GameTestHelper helper) {
        SimpleHomesGameTests.homesInUnloadedChunksTeleportAfterLoadingThem(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void anOldBlockOnlyHomeInAnUnloadedChunkLandsOnItsBlock(final GameTestHelper helper) {
        SimpleHomesGameTests.anOldBlockOnlyHomeInAnUnloadedChunkLandsOnItsBlock(helper);
    }
}
