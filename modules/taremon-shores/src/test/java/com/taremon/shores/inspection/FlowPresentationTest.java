package com.taremon.shores.inspection;
import com.taremon.anchorlib.environment.FlowVector;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class FlowPresentationTest {
 @Test void verticalForceHasPlainDirectionAndStrength(){assertEquals("Up · Low",FlowPresentation.summary(new FlowVector(0,.02,0),0));assertEquals("Down · High",FlowPresentation.summary(new FlowVector(0,-.2,0),0));}
 @Test void leftAndRightFollowTheAnimalFacing(){assertEquals("Left · Low",FlowPresentation.summary(new FlowVector(.02,0,0),0));assertEquals("Right · Medium",FlowPresentation.summary(new FlowVector(-.05,0,0),0));assertEquals("Right · Low",FlowPresentation.summary(new FlowVector(.02,0,0),180));}
 @Test void noFlowIsNotAStringifiedTelemetryObject(){assertEquals("None",FlowPresentation.summary(FlowVector.ZERO,0));assertEquals("Forward · Medium",FlowPresentation.summary(new FlowVector(0,0,.05),0));}
}
