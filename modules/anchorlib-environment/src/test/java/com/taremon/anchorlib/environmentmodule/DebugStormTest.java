package com.taremon.anchorlib.environmentmodule;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import com.taremon.anchorlib.environmentmodule.sky.*;
class DebugStormTest {
 @Test void stormIsImmediateAndRepeatedClicksDoNotRestartIt(){var d=new DebugEnvironment();d.weather(DebugEnvironment.WeatherOverride.STORM,200);assertEquals(1,d.rain(0));assertEquals(0,d.snow(.1));assertEquals(100,d.forcedLightning);long revision=d.revision;d.weather(DebugEnvironment.WeatherOverride.STORM,400);assertEquals(200,d.weatherSinceUnits);assertEquals(100,d.forcedLightning);assertEquals(revision,d.revision);var e=new EnvironmentView(1,false,0,100,1,0,0,.1,3,0,0,0,0,0,d.forcedLightning);assertTrue(e.strike(0).visible());}
 @Test void snowRemainsAnExplicitOverride(){var d=new DebugEnvironment();d.weather(DebugEnvironment.WeatherOverride.SNOW,0);assertEquals(1,d.snow(.8));d.weather(DebugEnvironment.WeatherOverride.RAIN,2);assertEquals(0,d.snow(.1));}
}
