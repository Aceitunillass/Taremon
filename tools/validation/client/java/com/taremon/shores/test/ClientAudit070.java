package com.taremon.shores.test;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.Button;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import com.taremon.anchorlib.inspection.client.*;
import com.taremon.shores.client.*;
import java.util.*;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
@EventBusSubscriber(modid="taremon_shores",value=Dist.CLIENT)
public final class ClientAudit070 {
 private static int ticks,waiting;
 private static <T>T field(Object o,String key) throws Exception{var f=o.getClass().getDeclaredField(key);f.setAccessible(true);return (T)f.get(o);}
 private static boolean press(Minecraft mc,String label){if(mc.screen==null)return false;for(var w:mc.screen.children())if(w instanceof Button b&&b.getMessage().getString().equals(label)){b.onPress();System.out.println("GUIDE_QA press="+label);return true;}return false;}
 private static void point(Minecraft mc,String key,boolean popup) throws Exception{
  if(!(mc.screen instanceof FieldGuideScreen))throw new IllegalStateException("Guide not open");var tips=(LinkedTooltips)field(mc.screen,"tips");List<GuideRichText.Link> links=popup?field(tips,"popupLinks"):field(mc.screen,"roots");
  var link=links.stream().filter(l->l.key().equals(key)).findFirst().orElseThrow(()->new IllegalStateException("Missing hover link "+key));double x=link.x()+link.width()/2.0,y=link.y()+link.height()/2.0;
  GLFW.glfwSetCursorPos(mc.getWindow().getWindow(),x*mc.getWindow().getWidth()/mc.getWindow().getGuiScaledWidth(),y*mc.getWindow().getHeight()/mc.getWindow().getGuiScaledHeight());var callback=net.minecraft.client.MouseHandler.class.getDeclaredMethod("onMove",long.class,double.class,double.class);
  callback.setAccessible(true);callback.invoke(mc.mouseHandler,mc.getWindow().getWindow(),x*mc.getWindow().getScreenWidth()/mc.getWindow().getGuiScaledWidth(),y*mc.getWindow().getScreenHeight()/mc.getWindow().getGuiScaledHeight());
  System.out.println("GUIDE_QA pointer="+mc.mouseHandler.xpos()+","+mc.mouseHandler.ypos());
  System.out.println("GUIDE_QA hover="+key+" popup="+popup);
 }
 @SubscribeEvent public static void tick(ClientTickEvent.Post event) throws Exception{
  if(!Boolean.getBoolean("taremon.clientAudit070"))return;var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null){if(++waiting>3000)mc.stop();return;}ticks++;
  if(ticks==5){mc.options.pauseOnLostFocus=false;mc.options.hideGui=false;mc.setScreen(null);}
  if(ticks==100){
   for(var entity:List.of(com.taremon.shores.ShoreContent.BORING_SPONGE.get().create(mc.level),com.taremon.shores.ShoreContent.CNIDARIAN.get().create(mc.level))){
    entity.setPos(0,100,0);entity.lerpTo(.3,100,.3,0,0,3);entity.tick();double first=entity.getX();
    if(!(first>0&&first<.3))throw new IllegalStateException("Position interpolation did not advance smoothly");
    entity.lerpTo(entity.lerpTargetX(),entity.lerpTargetY(),entity.lerpTargetZ(),15,0,3);
    entity.tick();entity.tick();entity.tick();if(Math.abs(entity.getX()-.3)>1e-6)throw new IllegalStateException("Rotation packet lost the pending movement target");
   }
   System.out.println("GUIDE_QA interpolation=passed both-nonliving-body-families");
  }
  if(ticks==300)GuideClient.open("");
  if(ticks==350)GuideClient.open("clam");
  if(ticks==400)press(mc,"Habitat");
  if(ticks==450)point(mc,"term:niche",false);
  if(ticks==520){var tips=(LinkedTooltips)field(mc.screen,"tips");if(tips.chain.cards().isEmpty()||!tips.chain.cards().getFirst().pinned)throw new IllegalStateException("Root tooltip failed to pin");point(mc,"term:genetics",true);}
  if(ticks==590){var tips=(LinkedTooltips)field(mc.screen,"tips");if(tips.chain.cards().size()<2||!tips.chain.cards().get(1).pinned)throw new IllegalStateException("Nested tooltip failed to pin");System.out.println("GUIDE_QA nestedPinned="+tips.chain.cards().size());}
  if(ticks==600){mc.screen.keyPressed(256,0,0);press(mc,"Food web");}
  if(ticks==650)press(mc,"Discoveries");
  if(ticks==690){mc.options.guiScale().set(3);mc.resizeDisplay();}
  if(ticks==740){mc.options.guiScale().set(2);mc.resizeDisplay();mc.setScreen(new OverlaySelectionScreen(mc.screen));}
  if(ticks==810){mc.setScreen(null);openIndividual(mc);}
  if(ticks==880)press(mc,"Biology");
  if(ticks==970){mc.setScreen(null);GuideClient.habitatEnabled=true;}
  if(Set.of(330,380,430,510,590,630,670,720,790,940,1020).contains(ticks)){
   int error=GL11.glGetError();System.out.println("GUIDE_QA tick="+ticks+" screen="+(mc.screen==null?"none":mc.screen.getClass().getSimpleName())+" size="+mc.getWindow().getGuiScaledWidth()+"x"+mc.getWindow().getGuiScaledHeight()+" glError="+error);
   if(error!=0)throw new IllegalStateException("GL error "+error);
   Screenshot.grab(mc.gameDirectory,"guide-"+ticks+".png",mc.getMainRenderTarget(),t->System.out.println("GUIDE_QA_CAPTURE "+t.getString()));
  }
  if(ticks==1080){System.out.println("GUIDE_QA_COMPLETE");mc.stop();}
 }
 private static void openIndividual(Minecraft mc){var server=mc.getSingleplayerServer();server.execute(()->{
  var level=server.overworld();var a=com.taremon.shores.ecology.EcosystemData.get(level).anchors.values().iterator().next();var p=server.getPlayerList().getPlayer(mc.player.getUUID());p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.teleportTo(a.pos.getX()+.5,a.pos.getY()+1,a.pos.getZ()+.5);
  p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(com.taremon.shores.ShoreContent.FAUNA_INSPECTOR.get()));var e=com.taremon.shores.ShoreContent.BORING_SPONGE.get().create(level);e.setPos(p.getX()+1,p.getY(),p.getZ());level.addFreshEntity(e);e.initializeManual(a);com.taremon.shores.network.InspectorNetwork.openSponge(p,e);
 });}
}
