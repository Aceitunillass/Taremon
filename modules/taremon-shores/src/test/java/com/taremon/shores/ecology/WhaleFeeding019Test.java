package com.taremon.shores.ecology;
import com.taremon.shores.client.WhaleFeedingPresentation;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class WhaleFeeding019Test {
 @Test void oneGapeRemainsOpenAcrossLungeThroatAndFilterClipChanges(){assertEquals(0,WhaleFeedingPresentation.aperture(-1));assertEquals(0,WhaleFeedingPresentation.aperture(0));assertEquals(1,WhaleFeedingPresentation.aperture(20));assertEquals(1,WhaleFeedingPresentation.aperture(40));assertEquals(1,WhaleFeedingPresentation.aperture(58));assertEquals(0,WhaleFeedingPresentation.aperture(80));double previous=0;for(int i=0;i<=1280;i++){double value=WhaleFeedingPresentation.aperture(i/16.);assertTrue(Double.isFinite(value)&&value>=0&&value<=1);assertTrue(Math.abs(value-previous)<.01,"Continuous rendered mouth, no reset when the handling clip changes");previous=value;}}
}
