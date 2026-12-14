package io.github.brainage04.simplehomes;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class SimpleHomesGameTest {
    @GameTest
    public void allHomeCommandsAreRegistered(final GameTestHelper helper) {
        SimpleHomesGameTests.allHomeCommandsAreRegistered(helper);
    }

    @GameTest
    public void operatorConfigCommandsSetReloadAndKeepExistingHomes(final GameTestHelper helper) {
        SimpleHomesGameTests.operatorConfigCommandsSetReloadAndKeepExistingHomes(helper);
    }

    @GameTest
    public void namedHomesRespectLimitsAndTeleport(final GameTestHelper helper) {
        SimpleHomesGameTests.namedHomesRespectLimitsAndTeleport(helper);
    }

    @GameTest
    public void homeSharingIsOwnerAndHomeScoped(final GameTestHelper helper) {
        SimpleHomesGameTests.homeSharingIsOwnerAndHomeScoped(helper);
    }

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
    public void rejectedTeleportDoesNotReportSuccess(final GameTestHelper helper) {
        SimpleHomesGameTests.rejectedTeleportDoesNotReportSuccess(helper);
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
    public void ownersRevokeGuestsWhoAreOffline(final GameTestHelper helper) {
        SimpleHomesGameTests.ownersRevokeGuestsWhoAreOffline(helper);
    }

    @GameTest
    public void homeofRefusesTwoOwnersWithTheSameName(final GameTestHelper helper) {
        SimpleHomesGameTests.homeofRefusesTwoOwnersWithTheSameName(helper);
    }

    @GameTest
    public void homesSavedWithOnlyABlockLandOnItsFloor(final GameTestHelper helper) {
        SimpleHomesGameTests.homesSavedWithOnlyABlockLandOnItsFloor(helper);
    }

    @GameTest
    public void homesInScaffoldingOrPowderSnowAreJudgedWhereTheyAre(final GameTestHelper helper) {
        SimpleHomesGameTests.homesInScaffoldingOrPowderSnowAreJudgedWhereTheyAre(helper);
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
    public void aHomeInsideTheGroundOfAnUnloadedChunkStillFails(final GameTestHelper helper) {
        SimpleHomesGameTests.aHomeInsideTheGroundOfAnUnloadedChunkStillFails(helper);
    }

    @GameTest
    public void vanillaTpLeavesTheDestinationChunkUnloaded(final GameTestHelper helper) {
        SimpleHomesGameTests.vanillaTpLeavesTheDestinationChunkUnloaded(helper);
    }

    @GameTest
    public void homesInLavaOrOverTheVoidFailWithoutMovingThePlayer(final GameTestHelper helper) {
        SimpleHomesGameTests.homesInLavaOrOverTheVoidFailWithoutMovingThePlayer(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void aHomeInLavaInAnUnloadedChunkFailsOnceTheChunkLoads(final GameTestHelper helper) {
        SimpleHomesGameTests.aHomeInLavaInAnUnloadedChunkFailsOnceTheChunkLoads(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void anOldBlockOnlyHomeInAnUnloadedChunkLandsOnItsBlock(final GameTestHelper helper) {
        SimpleHomesGameTests.anOldBlockOnlyHomeInAnUnloadedChunkLandsOnItsBlock(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void aSecondHomeRequestWhileTheChunkLoadsWaitsForTheLoadToo(
            final GameTestHelper helper) {
        SimpleHomesGameTests.aSecondHomeRequestWhileTheChunkLoadsWaitsForTheLoadToo(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void aFinishedLoadLeavesTheTicketAnotherLoadStillNeeds(final GameTestHelper helper) {
        SimpleHomesGameTests.aFinishedLoadLeavesTheTicketAnotherLoadStillNeeds(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void aTicketAnotherModTookAwayIsTakenAgainBeforeArriving(final GameTestHelper helper) {
        SimpleHomesGameTests.aTicketAnotherModTookAwayIsTakenAgainBeforeArriving(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void aFailedArrivalIsReportedAndGivesTheTicketBack(final GameTestHelper helper) {
        SimpleHomesGameTests.aFailedArrivalIsReportedAndGivesTheTicketBack(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void aPlayerWhoLeavesDuringTheLoadGivesTheTicketBack(final GameTestHelper helper) {
        SimpleHomesGameTests.aPlayerWhoLeavesDuringTheLoadGivesTheTicketBack(helper);
    }

    @GameTest(maxTicks = 1000000)
    public void aSpotOverTwoChunksLoadsBothAgainWhenAnotherModTakesOne(
            final GameTestHelper helper) {
        SimpleHomesGameTests.aSpotOverTwoChunksLoadsBothAgainWhenAnotherModTakesOne(helper);
    }
}
