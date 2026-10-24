package com.taremon.anchorlib.environmentmodule.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class WaveDiagnosticsTest {
 @Test void diagnosticCsvFormattingWorksForEveryExperimentalModeWithoutTouchingMinecraft(){for(var mode:WaveDiagnostics.Mode.values())for(boolean optimized:new boolean[]{false,true}){WaveDiagnostics.mode=mode;WaveDiagnostics.optimized=optimized;String[] fields=WaveDiagnostics.formatRow(.5,60,16000000,9000000,1234,0).strip().split(",");assertEquals(27,fields.length);assertEquals(mode.name(),fields[1]);assertEquals(optimized?"optimized":"original",fields[2]);assertEquals("60",fields[3]);assertEquals("1234",fields[14]);}WaveDiagnostics.mode=WaveDiagnostics.Mode.NORMAL;WaveDiagnostics.optimized=true;assertFalse(WaveDiagnostics.recording());}
}
