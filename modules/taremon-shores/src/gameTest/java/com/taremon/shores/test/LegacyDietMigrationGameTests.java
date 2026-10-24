package com.taremon.shores.test;
import net.minecraft.gametest.framework.*;import net.neoforged.neoforge.gametest.*;
/** Re-run old fixtures against the authorized COMPLETE.2.5 food contract, not superseded diets. */
@GameTestHolder("taremon_migrated_diet") @PrefixGameTestTemplate(false)
public final class LegacyDietMigrationGameTests {
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=60) public static void paidMolluskDetritusWaste(GameTestHelper h){SecondBatchGameTests.animalMealProducesPaidWasteAndPersists(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=40) public static void authorizedMolluskAndHermitDiets(GameTestHelper h){D23BehaviorGameTests.grazersDebitTheirActualDietAndIgnoreAnchorFood(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=130) public static void actualRescueAndPause(GameTestHelper h){D23BehaviorGameTests.pauseFreezesStarvationAndEatingCancelsItWithNbtPersistence(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=40) public static void filteringCompetitionAndMatter(GameTestHelper h){D23GameTests.realBivalvesCompeteForCellPoolAndIgnoreRetiredFood(h);}
 @GameTest(template="empty",templateNamespace="taremon_ai_focus",timeoutTicks=1250) public static void verticalFoodCacheAndPause(GameTestHelper h){ShoreGameTests.d222StationaryWaterPauseRemovalAndVerticalFood(h);}
}
