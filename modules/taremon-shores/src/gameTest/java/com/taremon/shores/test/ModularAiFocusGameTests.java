package com.taremon.shores.test;
import net.minecraft.gametest.framework.*;import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_ai_focus") @PrefixGameTestTemplate(false)
public final class ModularAiFocusGameTests {
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=1000) public static void realCarryAndDrop(GameTestHelper h){GullGameTests.actualBeakCarryAndGravityFractureTheSharedShell(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=100) public static void territorialContinuation(GameTestHelper h){ShoreGameTests.chonkyTerritorialFightDealsRealDamage(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=20) public static void healthyJuvenileFollow(GameTestHelper h){ChonkyFamilyGameTests.juvenileFollowsMotherWithoutAdultTerritorialActions(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=1500) public static void hermitInspection(GameTestHelper h){D23PendingGameTests.juvenileHermitPhysicallyRunsEveryInspectionPhaseBeforeOwnership(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=800) public static void waterExit(GameTestHelper h){GullGameTests.adultEmergesFromWaterAndCannotPursueDeepSubmergedPrey(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=100) public static void healthyAmbient(GameTestHelper h){D23ArchitectureGameTests.healthyDryGullChoosesObservableAmbientAction(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=180) public static void roofExit(GameTestHelper h){Wip12GameTests.gullEscapesLaterallyFromWaterUnderSolidRoof(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=80) public static void damageEscape(GameTestHelper h){D23ArchitectureGameTests.damagedGullBreaksSurveyAndEscapesAttacker(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=180) public static void surveyPersist(GameTestHelper h){D23ArchitectureGameTests.gullSurveyContinuesBeyondTwoSecondsAndReloadsRoute(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=240) public static void movingShellCapture(GameTestHelper h){GullGameTests.capturesMovingShelledPreyWithoutHovering(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=240) public static void movingBodyCapture(GameTestHelper h){GullGameTests.catchesMovingUnshelledPreyWithoutHovering(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=240) public static void movingSurfaceCapture(GameTestHelper h){GullGameTests.capturesMovingSurfacePreyWithoutEnteringWater(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=340) public static void elevatedRecovery(GameTestHelper h){GullGameTests.elevatedLegacyGullReturnsToGroundInsteadOfCeiling(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=20) public static void orphanStaysJuvenile(GameTestHelper h){D23PendingGameTests.chonkyOrphanKeepsJuvenileRangeAndNoAdultTerritory(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=350) public static void shellPlayPaysEnergy(GameTestHelper h){ShoreGameTests.shellSnatchUsesSameShellAndPlayingCostsEnergy(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=160) public static void hiddenPreyTriggersPhysicalSearch(GameTestHelper h){GullGameTests.dryFlightDetoursAroundActualSolidObstacle(h);}
}
