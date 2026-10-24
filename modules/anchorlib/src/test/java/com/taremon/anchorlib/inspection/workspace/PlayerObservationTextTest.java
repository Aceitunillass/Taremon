package com.taremon.anchorlib.inspection.workspace;
import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
class PlayerObservationTextTest {
 @Test void telemetryIsExcludedFromBiology(){assertFalse(PlayerObservationText.visibleBiology("Environment",new JsonObject()));assertFalse(PlayerObservationText.visibleBiology("Action trace",new JsonArray()));assertFalse(PlayerObservationText.visibleBiology("Internal node vector",new JsonPrimitive("[1,2,3]")));assertTrue(PlayerObservationText.visibleBiology("Age",new JsonPrimitive("2 days")));assertTrue(PlayerObservationText.visibleBiology("Energy",new JsonPrimitive(.8)));}
 @Test void FleeStartIsNotReportedAsCompletedEscape(){assertEquals("Started fleeing",PlayerObservationText.eventTitle("ESCAPED"));assertEquals("Started fleeing",PlayerObservationText.eventTitle("FLEE_STARTED"));assertTrue(PlayerObservationText.eventDetail("ESCAPED","").contains("not proof"));}
 @Test void identifiersAndRawObjectsDoNotLeak(){assertFalse(PlayerObservationText.clean("Follow 12345678-1234-1234-1234-123456789abc").contains("12345678"));assertFalse(PlayerObservationText.eventDetail("UNKNOWN","{trace=2}").contains("{"));}
}
