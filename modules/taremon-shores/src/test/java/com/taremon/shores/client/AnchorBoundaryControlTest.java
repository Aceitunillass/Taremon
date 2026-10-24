package com.taremon.shores.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class AnchorBoundaryControlTest {
 @Test void realBoundaryButtonActivatesAndRetainsTheRendererFlagUntilToggledAgain(){boolean before=InspectorScreen.overlay;try{InspectorScreen.overlay=false;int[] refresh={0};var button=InspectorScreen.boundaryButton(8,32,140,()->refresh[0]++);assertEquals("Anchor boundary OFF",button.getMessage().getString());button.onPress();assertTrue(InspectorScreen.overlay);var reopened=InspectorScreen.boundaryButton(8,32,140,()->refresh[0]++);assertEquals("Anchor boundary ON",reopened.getMessage().getString());reopened.onPress();assertFalse(InspectorScreen.overlay);assertEquals(2,refresh[0]);}finally{InspectorScreen.overlay=before;}}
}
