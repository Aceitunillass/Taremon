package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.network.InspectorNetwork;
import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.anchorlib.environmentmodule.sky.LocalSunBlockEntity;
import com.taremon.anchorlib.inspection.client.InspectorWorkspaceScreen;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Disposable-world integration harness. Loaded only by the explicit audit init script. */
@EventBusSubscriber(modid="taremon_shores", value=Dist.CLIENT)
public final class Pre1ClientAudit {
  private static final BlockPos CENTER=new BlockPos(0,64,0);
  private static int ticks, startup;
  private static volatile int stage;
  private static volatile boolean attackComplete;
  private static volatile int attackAtClientTick;
  private static CompletableFuture<Void> reload;
  private static final List<UUID> babies=new ArrayList<>();
  private static UUID anchor;
  private static volatile Throwable serverFailure;
  @SubscribeEvent public static void setup(FMLClientSetupEvent e){
    System.out.println("PRE1_HARNESS_SETUP enabled="+Boolean.getBoolean("taremon.pre1.clientAudit"));
    if(Boolean.getBoolean("taremon.pre1.clientAudit")) {
      NeoForge.EVENT_BUS.addListener(Pre1ClientAudit::tick);
      var watchdog=new Thread(()->{try{Thread.sleep(65000);}catch(InterruptedException ignored){return;}
        System.out.println("PRE1_WATCHDOG stage="+stage+" ticks="+ticks);
        for(var entry:Thread.getAllStackTraces().entrySet())
          if(entry.getKey().getName().equals("Render thread")||entry.getKey().getName().equals("Server thread")){
            System.out.println("PRE1_THREAD "+entry.getKey().getName()+" "+entry.getKey().getState());
            for(var frame:entry.getValue())System.out.println("  "+frame);
          }
      },"Pre1 validation watchdog");watchdog.setDaemon(true);watchdog.start();
    }
  }
  private static void shot(String name){var m=Minecraft.getInstance();Screenshot.grab(m.gameDirectory,name+".png",m.getMainRenderTarget(),c->System.out.println("PRE1_SCREENSHOT "+name));}
  private static void server(Runnable action){Minecraft.getInstance().getSingleplayerServer().execute(()->{try{action.run();}catch(Throwable failure){serverFailure=failure;throw failure;}});}
  private static void arena(){
    var m=Minecraft.getInstance();var s=m.getSingleplayerServer();var l=s.overworld();var data=EcosystemData.get(l);
    for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
      l.setBlock(CENTER.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
      for(int y=0;y<5;y++)l.setBlock(CENTER.offset(x,y,z),Blocks.WATER.defaultBlockState(),2);
    }
    l.setBlock(CENTER,ShoreContent.ANCHOR.get().defaultBlockState().setValue(EcosystemAnchorBlock.WATERLOGGED,true),3);
    var a=data.at(CENTER);if(a==null)a=data.add(CENTER,AnchorGeometry.CUBE_75);a.simulationRate(0);anchor=a.id;
    int index=0;
    for(var morph:ShoreMorph.values()){
      var e=ShoreContent.CREATURES.get(morph).get().create(l);e.setPos(-9+(index%7)*3,64,2+(index/7)*3);e.ecosystemId=a.id;l.addFreshEntity(e);data.register(e);
      e.debugCreateShell();if(e.shell()!=null)e.shell().step(e.shell().total());index++;
    }
    for(int i=0;i<4;i++){
      var e=ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(l);e.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(),null,.08);
      e.setPos(-2+i,65,0);e.ecosystemId=a.id;l.addFreshEntity(e);data.register(e);e.debugCreateShell();if(e.shell()!=null)e.shell().step(e.shell().total());babies.add(e.getUUID());
    }
    index=0;
    for(var morph:com.taremon.shores.fauna.FaunaMorph.values()){
      var e=ShoreContent.FAUNA.get(morph).get().create(l);e.ecosystemId=a.id;e.setPos(-10+(index%6)*4,65,-8+(index/6)*3);l.addFreshEntity(e);index++;
    }
    for(var morph:CnidarianMorph.values()){
      var e=ShoreContent.CNIDARIAN.get().create(l);e.initialize(a,morph,true);e.setPos(-3+index%3*2,65,6);l.addFreshEntity(e);index++;
    }
    int remains=0;
    for(var morph:new com.taremon.shores.fauna.FaunaMorph[]{com.taremon.shores.fauna.FaunaMorph.FORAGER_FISH,com.taremon.shores.fauna.FaunaMorph.HAGFISH})
      for(boolean skeleton:new boolean[]{false,true}){
        var c=ShoreContent.CARCASS.get().create(l);c.initializeFauna(a.id,UUID.randomUUID(),morph.key(),1);
        if(skeleton)c.consume(100);c.setPos(-6+remains*3,64,1);l.addFreshEntity(c);remains++;
      }
    System.out.println("PRE1_REMAINS_READY count="+remains);
    var grid=a.grid(l.dimension().location().toString());
    for(int i=0;i<28;i++){
      double x=-9+i%7*3,z=-8+i/7*3;long key=grid.cellAt(x+.5,64.1,z+.5);
      var o=a.biology.spawn(key,SessileOrganism.Kind.MACROALGAE);o.algalMorph=AlgalMorph.values()[i%AlgalMorph.count()];o.x=x+.5;o.y=.05;o.z=z+.5;o.face=Direction.UP.ordinal();o.biomass=2;
    }
    var sunPos=CENTER.above(10);l.setBlock(sunPos,ShoreContent.LOCAL_SUN.get().defaultBlockState(),3);
    var sun=(LocalSunBlockEntity)l.getBlockEntity(sunPos);sun.initialize();sun.modules().setItem(0,new net.minecraft.world.item.ItemStack(com.taremon.anchorlib.environmentmodule.EnvironmentContent.TIDAL_MOON.get()));a.synchronizeSolar(l);
    a.clock.restore(0,8000); // Finish the installation fade without advancing animal ecology.
    TerrainFixture.ready(l,a);
    var environment=a.environment(l);environment.debugBudget();
    for(var organism:a.biology.organisms()){
      environment.cell(organism.cellKey);a.spatial(l).request(organism.cellKey);
      if(organism.kind==SessileOrganism.Kind.MACROALGAE){organism.surfaceMask=AlgalSurfaceLayout.fallback(organism.visualSeed,organism.biomass);organism.support=BlockPos.containing(CENTER.getX()+organism.x,CENTER.getY()-1,CENTER.getZ()+organism.z).asLong();}
      var stocks=a.biology.cell(organism.cellKey);stocks.known=stocks.aquatic=stocks.oxygenKnown=true;stocks.oxygen=.9;stocks.abiotic=20;
    }
    for(int x=-9;x<=9;x+=3)for(int z=-9;z<=9;z+=3){long k=grid.cellAt(CENTER.getX()+x+.5,CENTER.getY()+4.1,CENTER.getZ()+z+.5);environment.cell(k);}
    var p=s.getPlayerList().getPlayers().getFirst();p.setGameMode(GameType.CREATIVE);p.connection.teleport(0,65,-4,0,12);
    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING,20000));
    System.out.println("PRE1_ARENA_READY anchor="+a.id+" babies="+babies.size());
  }
  private static void tick(ClientTickEvent.Post e){
    var m=Minecraft.getInstance();
    if(serverFailure!=null)throw new IllegalStateException("Pre1 server-side smoke action failed",serverFailure);
    if(stage==6){if(++ticks==20){System.out.println("PRE1_CLIENT_SUCCESS saved-disconnected");m.stop();}return;}
    if(m.level==null||m.player==null||m.getSingleplayerServer()==null){if(++startup==200){System.out.println("PRE1_WAITING screen="+(m.screen==null?"null":m.screen.getClass().getName())+" overlay="+m.getOverlay());shot("pre1_startup_wait");}
      if(startup>800)throw new IllegalStateException("Pre1 disposable world did not load; screen="+m.screen);return;}
    ticks++;
    if(stage==0&&ticks==20){m.options.guiScale().set(2);m.resizeDisplay();m.options.pauseOnLostFocus=false;m.options.renderDistance().set(5);m.options.simulationDistance().set(5);server(Pre1ClientAudit::arena);}
    if(stage==0&&ticks==120){
      try{int pages=0;for(var view:com.taremon.shores.client.BiologyClient.VIEWS.values()){
        var renderer=view.renderer;var field=renderer.getClass().getDeclaredField("meshes");field.setAccessible(true);pages+=((List<?>)field.get(renderer)).size();
      }System.out.println("PRE1_BIOLOGY_PAGES "+pages);if(pages==0)throw new IllegalStateException("Loaded algae fixture did not produce render pages");
      var f=com.taremon.anchorlib.environmentmodule.client.WaveRenderer.class.getDeclaredField("surfaces");f.setAccessible(true);System.out.println("PRE1_WAVE_SURFACES "+((Map<?,?>)f.get(null)).size());
      }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
      shot("pre1_arena_before_reload");server(()->{var s=m.getSingleplayerServer();var p=s.getPlayerList().getPlayers().getFirst();InspectorNetwork.open(p,CENTER);});}
    if(stage==0&&ticks==160){if(!(m.screen instanceof InspectorWorkspaceScreen))throw new IllegalStateException("Inspector payload did not open workspace");shot("pre1_inspector");m.setScreen(null);}
    if(stage==0&&ticks==180){server(()->EcosystemData.get(m.getSingleplayerServer().overworld()).anchors.get(anchor).simulationRate(2));}
    if(stage==0&&ticks>=190&&ticks%10==0&&!attackComplete){server(()->{
      if(attackComplete)return;
      var l=m.getSingleplayerServer().overworld();var a=EcosystemData.get(l).anchors.get(anchor);
      if(a.paused()||a.structure().preparing())return;
      var b=l.getEntity(babies.getFirst());if(b==null)throw new IllegalStateException("Missing juvenile attack subject");
      b.hurt(l.damageSources().playerAttack(m.getSingleplayerServer().getPlayerList().getPlayers().getFirst()),.1f);
      attackAtClientTick=ticks;attackComplete=true;System.out.println("PRE1_PLAYER_ATTACK_COMPLETED running="+!a.paused());
    });}
    if(stage==0&&ticks>1200&&!attackComplete)throw new IllegalStateException("Real Anchor preparation did not finish before the client audit deadline");
    if(stage==0&&attackComplete&&ticks>=attackAtClientTick+20){shot("pre1_snail_after_attack");reload=m.reloadResourcePacks();stage=1;ticks=0;System.out.println("PRE1_RELOAD_STARTED");}
    if(stage==1&&reload.isDone()){reload.join();stage=2;ticks=0;System.out.println("PRE1_RELOAD_COMPLETED");}
    if(stage==2&&ticks==80){shot("pre1_after_reload");server(()->{var s=m.getSingleplayerServer();var p=s.getPlayerList().getPlayers().getFirst();p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(s.getLevel(Level.NETHER),new Vec3(0,90,0),Vec3.ZERO,0,0,net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));});stage=3;ticks=0;}
    if(stage==3&&m.level.dimension().equals(Level.NETHER)&&ticks>50){System.out.println("PRE1_NETHER_LOADED");server(()->{var s=m.getSingleplayerServer();var p=s.getPlayerList().getPlayers().getFirst();p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(s.overworld(),new Vec3(0,65,-4),Vec3.ZERO,0,12,net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));});stage=4;ticks=0;}
    if(stage==4&&m.level.dimension().equals(Level.OVERWORLD)&&ticks>100){shot("pre1_dimension_return");stage=5;ticks=0;System.out.println("PRE1_DIMENSION_RETURNED");}
    if(stage==5&&ticks==50){System.out.println("PRE1_DISCONNECT_BEGIN");stage=6;ticks=0;m.level.disconnect();m.disconnect(new TitleScreen());System.out.println("PRE1_DISCONNECT_RETURNED");}
    if(stage!=0&&ticks>1600)throw new IllegalStateException("Pre1 stage timed out: "+stage);
  }
}
