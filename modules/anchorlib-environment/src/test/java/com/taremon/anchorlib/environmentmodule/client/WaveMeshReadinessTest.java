package com.taremon.anchorlib.environmentmodule.client;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WaveMeshReadinessTest {
 @Test void startupOverlayWaitsForItsReplacementInsteadOfDoubleBlendingWithOldWater(){var gate=new WaveMeshReadiness();var oldMesh=new Object();var rebuilt=new Object();gate.request(7,oldMesh);assertFalse(gate.ready(7,oldMesh,false,true));assertFalse(gate.ready(7,rebuilt,true,true));assertFalse(gate.ready(7,rebuilt,false,false));assertTrue(gate.ready(7,rebuilt,false,true));}
 @Test void unrelatedSectionsAndPreviousRebuildsCannotEnableNewWater(){var gate=new WaveMeshReadiness();var oldMesh=new Object();var first=new Object();var second=new Object();gate.request(7,oldMesh);assertFalse(gate.ready(8,first,false,true));assertTrue(gate.ready(7,first,false,true));gate.request(7,first);assertFalse(gate.ready(7,first,false,true));assertTrue(gate.ready(7,second,false,true));gate.clear();assertFalse(gate.requested(7));assertFalse(gate.ready(7,second,false,true));}
}
