package com.taremon.anchorlib.inspection.workspace;
import org.junit.jupiter.api.Test;
import com.google.gson.*;
import static org.junit.jupiter.api.Assertions.*;
class InspectorFieldFormatTest {
 @Test void smallFluxIsReadableWithoutChangingItsTypedValue(){var v=new JsonPrimitive(.00001234);assertEquals("0.000012",InspectorFieldFormat.value("Oxygen Produced /t",v));assertEquals(.00001234,v.getAsDouble());}
 @Test void nestedGeneticsCannotCrashFields(){var o=new JsonObject();o.addProperty("cohorts",4);assertEquals(o.toString(),InspectorFieldFormat.value("Population genetics",o));}
 @Test void ordinaryStatsAndCountsRetainTheirFormats(){assertEquals("0.65",InspectorFieldFormat.value("Energy",new JsonPrimitive(.65)));assertEquals("3",InspectorFieldFormat.value("Coral population",new JsonPrimitive(3)));}
 @Test void nullAndLabelsAreReadable(){assertEquals("Unavailable",InspectorFieldFormat.value("Field",JsonNull.INSTANCE));assertEquals("HEALTHY",InspectorFieldFormat.value("Bleaching State",new JsonPrimitive("HEALTHY")));}
}
