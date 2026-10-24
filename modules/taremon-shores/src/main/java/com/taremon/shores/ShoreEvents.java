package com.taremon.shores;

import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class ShoreEvents {
  public static void register(IEventBus b) {
    b.addListener(InspectorNetwork::register);
    b.addListener(com.taremon.shores.guide.GuideNetwork::register);
    b.addListener(com.taremon.shores.audio.AnimalSpeechNetwork::register);
    b.addListener(com.taremon.shores.audio.whale.WhaleNetwork::register);
    b.addListener(com.taremon.shores.biology.BiologyNetwork::register);
    b.addListener(ShoreEvents::attributes);
    b.addListener(ShoreEvents::items);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::clock);
    NeoForge.EVENT_BUS.addListener(com.taremon.shores.biology.LabCommands::register);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::tick);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::inspect);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::inspectInteract);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::logout);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::stop);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::unload);
    NeoForge.EVENT_BUS.addListener(ShoreEvents::entityLeft);
  }

  private static void inspect(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
    if (e.getEntity().getMainHandItem().is(ShoreContent.FAUNA_INSPECTOR.get())
        || e.getEntity().getOffhandItem().is(ShoreContent.FAUNA_INSPECTOR.get())) {
      if (e.getTarget() instanceof com.taremon.shores.entity.ArticulatedBody c) {
        e.setCanceled(true);
        if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
          InspectorNetwork.openIndividual(p, c);
      } else if (com.taremon.shores.biology.BroodInspection.supported(e.getTarget())) {
        e.setCanceled(true);
        if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
          InspectorNetwork.openAdditional(p, e.getTarget());
      } else if (e.getTarget() instanceof com.taremon.shores.entity.PorousBody sponge) {
        e.setCanceled(true);
        if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
          InspectorNetwork.openSponge(p, sponge);
      } else if (e.getTarget() instanceof com.taremon.shores.entity.ShellEntity shell) {
        e.setCanceled(true);
        if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
          InspectorNetwork.openShell(p, shell);
      }
    }
  }

  private static void inspectInteract(
      net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
    if (e.getEntity().isCreative()
        && e.getTarget() instanceof com.taremon.shores.fauna.ForagingBody whale
        && whale.whale()
        && e.getEntity().getItemInHand(e.getHand()).getItem()
            instanceof com.taremon.shores.fauna.SafeFaunaSpawnEgg egg
        && egg.shoreCrabEgg()) {
      boolean ok =
          whale.level().isClientSide
              || egg.placeOnWhale(
                  (net.minecraft.server.level.ServerLevel) whale.level(),
                  whale,
                  e.getEntity().getItemInHand(e.getHand()));
      e.setCanceled(true);
      e.setCancellationResult(
          ok
              ? net.minecraft.world.InteractionResult.SUCCESS
              : net.minecraft.world.InteractionResult.FAIL);
      return;
    }
    if (e.getEntity().isCreative()
        && e.getTarget() instanceof com.taremon.shores.biology.ColonialHost) {
      boolean handled = false, ok = false;
      if (e.getEntity().getItemInHand(e.getHand()).getItem()
          instanceof com.taremon.shores.biology.BiologySpawnItem item) {
        handled = item.kind.equals("macroalgae") || item.kind.equals("boring_sponge");
        if (handled && e.getTarget().level() instanceof net.minecraft.server.level.ServerLevel l)
          ok =
              item.kind.equals("macroalgae")
                  ? com.taremon.shores.biology.SkinColonies.introduceAlgae(l, e.getTarget())
                  : com.taremon.shores.biology.SkinColonies.introduceSponge(l, e.getTarget());
      }
      if (e.getEntity().getItemInHand(e.getHand()).getItem()
          instanceof com.taremon.shores.reef.ReefSpawnItem) {
        handled = true;
        if (e.getTarget().level() instanceof net.minecraft.server.level.ServerLevel l) {
          var a =
              com.taremon.shores.biology.BiologySpawnItem.anchor(l, e.getTarget().blockPosition());
          if (a != null) {
            var r =
                (com.taremon.shores.reef.ReefEchinodermEntity)
                    com.taremon.shores.ShoreContent.FAUNA
                        .get(com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM)
                        .get()
                        .create(l);
            r.ecosystemId = a.id;
            for (var socket :
                ((com.taremon.shores.biology.ColonialHost) e.getTarget()).colonySockets())
              if (r.settleOnHost(l, e.getTarget(), socket.id())) {
                ok = l.addFreshEntity(r);
                if (ok) a.participants.register(r);
                break;
              }
          }
        }
      }
      if (handled) {
        e.setCanceled(true);
        e.setCancellationResult(
            e.getTarget().level().isClientSide || ok
                ? net.minecraft.world.InteractionResult.SUCCESS
                : net.minecraft.world.InteractionResult.FAIL);
        return;
      }
    }
    if (e.getEntity().isCreative()
        && e.getEntity().getItemInHand(e.getHand()).getItem()
            instanceof com.taremon.shores.biology.CnidarianSpawnItem item
        && e.getTarget() instanceof com.taremon.shores.entity.ShellEntity shell) {
      boolean ok =
          !(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
              || item.attachToShell(p.serverLevel(), shell);
      e.setCanceled(true);
      e.setCancellationResult(
          ok
              ? net.minecraft.world.InteractionResult.SUCCESS
              : net.minecraft.world.InteractionResult.FAIL);
      return;
    }
    if (e.getEntity().isCreative()
        && e.getEntity().getItemInHand(e.getHand()).getItem()
            instanceof com.taremon.shores.biology.CnidarianSpawnItem item
        && e.getTarget() instanceof com.taremon.shores.biology.ColonialHost) {
      boolean ok =
          !(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)
              || item.attachToHost(p.serverLevel(), e.getTarget());
      e.setCanceled(true);
      e.setCancellationResult(
          ok
              ? net.minecraft.world.InteractionResult.SUCCESS
              : net.minecraft.world.InteractionResult.FAIL);
      return;
    }
    if (!e.getEntity().getItemInHand(e.getHand()).is(ShoreContent.FAUNA_INSPECTOR.get())) return;
    if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) {
      if (e.getTarget() instanceof com.taremon.shores.entity.ArticulatedBody c)
        InspectorNetwork.openIndividual(p, c);
      else if (e.getTarget() instanceof com.taremon.shores.entity.PorousBody sponge)
        InspectorNetwork.openSponge(p, sponge);
      else if (e.getTarget() instanceof com.taremon.shores.entity.ShellEntity shell)
        InspectorNetwork.openShell(p, shell);
      else InspectorNetwork.openAdditional(p, e.getTarget());
    }
    if (e.getTarget() instanceof com.taremon.anchorlib.ecology.EcologicalParticipant
        || e.getTarget() instanceof com.taremon.shores.entity.ShellEntity) {
      e.setCanceled(true);
      e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }
  }

  private static void attributes(EntityAttributeCreationEvent e) {
    ShoreContent.FAUNA
        .values()
        .forEach(t -> e.put(t.get(), com.taremon.shores.fauna.MetabolicBody.attributes().build()));
    e.put(ShoreContent.GULL.get(), com.taremon.shores.entity.FlightBody.attributes().build());
    ShoreContent.CREATURES.forEach(
        (m, t) -> e.put(t.get(), com.taremon.shores.entity.ArticulatedBody.attributes(m).build()));
  }

  private static void items(BuildCreativeModeTabContentsEvent e) {
    if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
      e.accept(ShoreContent.FAUNA_INSPECTOR.get());
    if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS)
      ShoreContent.ITEMS.getEntries().forEach(i -> e.accept(i.get()));
  }

  private static void clock(LevelTickEvent.Pre e) {
    if (e.getLevel() instanceof ServerLevel s) EcosystemData.get(s).advanceClocks(s);
  }

  private static void tick(LevelTickEvent.Post e) {
    if (e.getLevel() instanceof ServerLevel s) {
      EcosystemData.get(s).tick(s);
      InspectorNetwork.tick(s);
      com.taremon.shores.guide.GuideNetwork.observe(s);
      com.taremon.shores.biology.BiologyNetwork.tick(s);
      com.taremon.shores.audio.whale.WhaleCoordinator.tick(s);
    }
  }

  private static void entityLeft(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) {
    if (e.getLevel() instanceof ServerLevel l
        && e.getEntity() instanceof com.taremon.shores.fauna.ForagingBody w
        && w.whale()) com.taremon.shores.audio.whale.WhaleCoordinator.left(l, w.getUUID());
  }

  private static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload e) {
    if (e.getLevel() instanceof ServerLevel l)
      com.taremon.shores.audio.whale.WhaleCoordinator.unload(l);
  }

  private static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
    InspectorNetwork.logout(e.getEntity().getUUID());
    com.taremon.shores.biology.BiologyNetwork.logout(e.getEntity().getUUID());
  }

  private static void stop(ServerStoppedEvent e) {
    com.taremon.shores.audio.whale.WhaleCoordinator.clear();
    InspectorNetwork.clear();
    com.taremon.shores.biology.BiologyNetwork.clear();
    com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents.clear();
  }
}
