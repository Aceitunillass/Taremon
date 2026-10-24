package com.taremon.shores.client;

import com.google.gson.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.biology.inspection.GenomeInspectorCodec;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Client-local prose reconstruction and semantic page cache. */
public final class InspectorClientData {
  private static final InspectorSectionCache CACHE = new InspectorSectionCache();
  private static InspectorProtocol.Document base;
  private static String active = "";
  private static int page;
  private static String lastError = "";
  private static boolean pageFailed;
  private static final InspectorRequestSchedule schedule=new InspectorRequestSchedule();

  public static void invalidateView() {
    if (base != null) CACHE.invalidate(base.target());
  }

  public static void clear() {
    CACHE.clear();
    schedule.clear();
    base = null;
    active = "";
    page = 0;
    lastError = "";
    pageFailed=false;
  }

  public static void receive(InspectorProtocol.Document d) {
    ShoreClient.prepareWorld();
    if (d.base()) {
      var ui = d.ui();
      if (ui.has("locate")) {
        InspectorLocate.receive(ui);
        return;
      }
      if (ui.has("debugResult")) {
        lastError = ui.get("debugResult").getAsString();
        pageFailed=false;
        publish(false);
        return;
      }
      if (ui.has("cellReadout") || ui.has("biomassInspector") || ui.has("removed")) {
        InspectorNetwork.clientSnapshot.accept(ui.toString());
        if (ui.has("removed")) {
          base = null;
          active = "";
          CACHE.clear();
          schedule.clear();pageFailed=false;
        }
        return;
      }
      boolean changed = base == null || !base.target().equals(d.target());
      base = d;
      if (changed) {
        schedule.clear();
        for(String key:List.of("biology","mind","genome","history","relations","shell","weather","individuals","trends"))if(d.revisions().containsKey(key))schedule.warm(List.of(key));
        active = "";
        page = 0;
        lastError = "";pageFailed=false;
      }
      publish(d.ui().has("open") && d.ui().get("open").getAsBoolean());
    } else {
      if (base == null || !base.target().equals(d.target())) return;
      CACHE.accept(d);
      schedule.complete(new InspectorRequestSchedule.Page(d.section(),d.page()));
      if (d.section().equals(active) && d.page() == page) {lastError=d.error();pageFailed=!lastError.isEmpty();publish(false);}
    }
  }

  /** Prefetch only the selected subject, never every organism in the Anchor. */
  public static void warmTick() {
    var mc=Minecraft.getInstance();
    if(base==null||mc.level==null||!(mc.screen instanceof com.taremon.anchorlib.inspection.client.InspectorWorkspaceScreen))return;
    pump();
  }

  private static boolean ready(InspectorRequestSchedule.Page p){
    return CACHE.get(base.target(),p.section(),p.index())!=null &&
      (!p.section().equals("genome") || CACHE.known(base.target(),p.section(),p.index())==base.revisions().getOrDefault(p.section(),-1L));
  }
  private static void pump(){
    if(base==null||Minecraft.getInstance().level==null)return;
    long now=System.nanoTime()/50_000_000;
    var selected=active.isEmpty()?null:new InspectorRequestSchedule.Page(active,page);
    int interval=active.equals("genome")?0:active.equals("mind")?5:20;
    var next=schedule.next(selected,InspectorClientData::ready,now,interval);
    if(next==null)return;
    if(!available(next.section())){schedule.complete(next);if(next.section().equals(active)){lastError="UNKNOWN_SECTION";pageFailed=true;publish(false);}return;}
    PacketDistributor.sendToServer(new InspectorNetwork.SectionRequest(new InspectorProtocol.SectionRequest(
      base.target(),next.section(),CACHE.known(base.target(),next.section(),next.index()),next.index())));
  }

  public static boolean available(String section) {
    return base != null && base.revisions().containsKey(section);
  }

  public static int page() {
    return page;
  }

  public static boolean hasNext() {
    if (base == null) return false;
    var d = CACHE.get(base.target(), active, page);
    return d != null && d.hasNext();
  }

  public static void turn(int delta) {
    if (delta > 0 && !hasNext()) return;
    page = Math.max(0, page + delta);
    pump();
    publish(false);
  }

  public static void show(String section) {
    if (!Objects.equals(section, active)) {
      active = section;
      page = 0;
      lastError="";pageFailed=false;
      publish(false);
    }
    pump();
  }


  private static void publish(boolean open) {
    if (base == null) return;
    var ui = base.ui();
    ui.addProperty("open", open);
    if (!lastError.isEmpty()) ui.addProperty("inspectorError", lastError);
    boolean individual = ui.has("individualInspector");
    if (individual && available("psychology") && ui.has("selected"))
      ui.getAsJsonObject("selected").add("Psychology", new JsonObject());
    var cached = CACHE.get(base.target(), active, page);
    if (cached != null) {
      var data = cached.ui();
      JsonObject destination =
          individual && ui.has("selected") ? ui.getAsJsonObject("selected") : ui;
      for (var e : data.entrySet())
        if (!Set.of(
                "sections",
                "inspectorTarget",
                "section",
                "page",
                "hasNext",
                "revision",
                "unchanged",
                "open")
            .contains(e.getKey())) {
          if (e.getKey().equals("history")) ui.add(e.getKey(), e.getValue());
          else destination.add(e.getKey(), e.getValue());
        }
      ui.addProperty("page", page);
      ui.addProperty("hasNext", cached.hasNext());
      expand(destination);
    }
    if(pageFailed) {
      var destination=individual&&ui.has("selected")?ui.getAsJsonObject("selected"):ui;
      destination.addProperty("workspaceSection",active);
      destination.addProperty("sectionUnavailable",true);
      ui.addProperty("inspectorError",lastError.equals("INVALID_TARGET")?"This subject is no longer available. Select it again.":"This page is unavailable. Retrying…");
    }
    InspectorNetwork.clientSnapshot.accept(ui.toString());
  }

  private static void expand(JsonObject d) {
    if (d.has("genomeCompact"))
      d.add("genome", GenomeInspectorCodec.expand(d.getAsJsonObject("genomeCompact")));
    if (d.has("parentGenomes"))
      for (var e : d.getAsJsonArray("parentGenomes")) expand(e.getAsJsonObject());
    if (d.has("populationGenetics"))
      for (var e : d.getAsJsonObject("populationGenetics").getAsJsonArray("cohorts"))
        expand(e.getAsJsonObject());
  }

  private InspectorClientData() {}
}
