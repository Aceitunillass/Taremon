package com.taremon.anchorlib.inspection.client;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
class GuideHoverTest {
 @Test void navigationIsClickableButNotHoverable(){var n=GuideRichText.Link.navigation(10,10,300,25,"clam","Clam");assertTrue(n.contains(200,20));assertTrue(GuideRichText.hoveredLink(List.of(n),200,20).isEmpty());}
 @Test void exactUnderlinedTextOnly(){var n=GuideRichText.Link.navigation(10,10,300,25,"clam","Clam");var t=new GuideRichText.Link(45,17,24,11,"clam","Clam");var links=List.of(n,t);assertEquals(t,GuideRichText.hoveredLink(links,50,20).orElseThrow());for(double[] p:new double[][]{{44.9,20},{69,20},{50,16.9},{50,28},{300,20}})assertTrue(GuideRichText.hoveredLink(links,p[0],p[1]).isEmpty());}
 @Test void resizedCardsFollowTextAndStayOnScreen(){var c=new TooltipChain();c.hover(0,"term:gene_0",new TooltipChain.Rect(620,360,15,10),640,400,0);c.fit(0,160,80,640,400);assertEquals(160,c.cards().getFirst().rect.width());assertEquals(80,c.cards().getFirst().rect.height());c.fit(0,300,350,640,400);var r=c.cards().getFirst().rect;assertEquals(350,r.height());assertTrue(r.x()>=4&&r.y()>=4&&r.x()+r.width()<=636&&r.y()+r.height()<=396);assertFalse(c.cards().getFirst().pinned);}
}
