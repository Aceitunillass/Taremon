package com.taremon.shores.inspection;

import java.util.*;
import com.google.gson.*;
import com.taremon.anchorlib.inspection.workspace.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;

public final class ShoreDebug {
  public record Context(ServerLevel level, EcosystemData.Anchor anchor, Object subject, UUID id) {}

  private static DebugAction<Context> action(
      String id,
      String label,
      boolean confirm,
      java.util.function.Predicate<Context> ok,
      java.util.function.BiFunction<Context, JsonObject, String> run) {
    return new DebugAction<>(id, label, "Actions", ok, confirm, new JsonObject(), run);
  }

  public static List<DebugAction<Context>> actions(Context c) {
    var list = new ArrayList<DebugAction<Context>>();
    list.add(
        action(
            "refill_cells",
            "Refill cells",
            false,
            x -> x.subject instanceof EcosystemData.Anchor,
            (x, p) -> x.anchor.spatial(x.level).requestInitialRefill()));
    list.add(
        action(
            "expand_anchor_cube93",
            "Expand Anchor to cube 93³",
            true,
            x ->
                x.subject instanceof EcosystemData.Anchor
                    && !x.anchor.geometry.equals(
                        com.taremon.anchorlib.environment.AnchorGeometry.CUBE_93),
            (x, p) ->
                EcosystemData.get(x.level).expand(x.level, x.anchor)
                    ? "OK"
                    : "Expansion overlaps another Anchor"));
    list.add(
        action(
            "hunger",
            "Force Hunger",
            false,
            x -> x.subject instanceof ArticulatedBody || x.subject instanceof FlightBody,
            (x, p) -> {
              if (x.subject instanceof ArticulatedBody a) a.hunger = 1000;
              else ((FlightBody) x.subject).hunger = 1000;
              return "OK";
            }));
    list.add(
        action(
            "energy",
            "Restore Energy",
            false,
            x -> x.subject instanceof ArticulatedBody || x.subject instanceof FlightBody,
            (x, p) -> {
              if (x.subject instanceof ArticulatedBody a) a.energy = 1000;
              else ((FlightBody) x.subject).energy = 1000;
              return "OK";
            }));
    list.add(
        action(
            "happiness",
            "Restore Happiness",
            false,
            x -> x.subject instanceof ArticulatedBody || x.subject instanceof FlightBody,
            (x, p) -> {
              if (x.subject instanceof ArticulatedBody a) a.happiness = 1000;
              else ((FlightBody) x.subject).happiness = 1000;
              return "OK";
            }));
    list.add(
        action(
            "heal",
            "Heal",
            false,
            x -> x.subject instanceof net.minecraft.world.entity.LivingEntity,
            (x, p) -> {
              var a = (net.minecraft.world.entity.LivingEntity) x.subject;
              a.setHealth(a.getMaxHealth());
              return "OK";
            }));
    list.add(
        action(
            "reevaluate",
            "Reevaluate AI",
            false,
            x -> x.subject instanceof ArticulatedBody,
            (x, p) -> {
              ((ArticulatedBody) x.subject).debugReevaluate();
              return "OK";
            }));
    list.add(
        action(
            "pause",
            "Pause / Resume",
            false,
            x -> x.subject instanceof ArticulatedBody || x.subject instanceof PorousBody,
            (x, p) -> {
              if (x.subject instanceof ArticulatedBody a) a.debugPause();
              else ((PorousBody) x.subject).debugPause();
              return "OK";
            }));
    list.add(
        action(
            "pearl",
            "Grow Pearl",
            false,
            x -> x.subject instanceof ArticulatedBody a && a.morph() == ShoreMorph.OYSTER,
            (x, p) -> {
              ((ArticulatedBody) x.subject).setPearl(8400);
              return "OK";
            }));
    list.add(
        action(
            "complete_shell",
            "Complete Shell",
            false,
            x -> x.subject instanceof ArticulatedBody a && !a.morph().shell.isEmpty(),
            (x, p) -> {
              var a = (ArticulatedBody) x.subject;
              a.debugCreateShell();
              if (a.shell() == null) return "UNAVAILABLE";
              a.shell().step(a.shell().constructionLimit());
              return "OK";
            }));
    list.add(
        action(
            "remove_shell",
            "Remove Shell",
            true,
            x -> x.subject instanceof ArticulatedBody a && a.shell() != null,
            (x, p) -> {
              ((ArticulatedBody) x.subject).dropShell();
              return "OK";
            }));
    list.add(
        action(
            "damage_shell",
            "Damage Shell",
            true,
            x -> x.subject instanceof ArticulatedBody a && a.shell() != null,
            (x, p) -> {
              var shell = ((ArticulatedBody) x.subject).shell();
              for (int i :
                  com.taremon.shores.ecology.ShellImpact.fracture(
                      shell.kind(), shell.voxels, shell.step(), 4))
                if (shell.removeFragment(i)) return "OK";
              return "UNAVAILABLE";
            }));
    list.add(
        action(
            "compatible_shell",
            "Give Random Compatible Shell",
            false,
            x -> x.subject instanceof ArticulatedBody a && a.morph() == ShoreMorph.HERMIT_CRAB,
            (x, p) -> {
              var animal = (ArticulatedBody) x.subject;
              var shell = com.taremon.shores.ShoreContent.SHELL.get().create(x.level);
              shell.kind(
                  animal.babyVisual()
                      ? (x.level.random.nextBoolean() ? "baby_mollusk_shell" : "baby_murex_shell")
                      : (x.level.random.nextBoolean() ? "mollusk_shell" : "murex_shell"));
              if (!animal.babyVisual() && !shell.reusable()) return "UNAVAILABLE";
              shell.step(shell.total());
              if (!shell.protectsHermit(animal)) return "UNAVAILABLE";
              shell.setPos(animal.position());
              if (!x.level.addFreshEntity(shell)) return "FAILED";
              shell.attach(animal);
              return "OK";
            }));
    list.add(
        action(
            "shell_search",
            "Reevaluate Shell Search",
            false,
            x -> x.subject instanceof ArticulatedBody a && a.morph() == ShoreMorph.HERMIT_CRAB,
            (x, p) -> {
              ((ArticulatedBody) x.subject).debugReevaluate();
              return "OK";
            }));
    list.add(
        action(
            "adult",
            "Set Adult",
            true,
            x ->
                x.subject instanceof BiologicalOrganism b
                    && b.lifeHistoryState().stage()
                        == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.AgeStage.BABY,
            (x, p) -> {
              if (x.subject instanceof ArticulatedBody animal)
                return animal.debugSetAdult() ? "OK" : "UNAVAILABLE";
              var a = (BiologicalOrganism) x.subject;
              var tag = new CompoundTag();
              a.lifeHistoryState().save(tag);
              tag.putString("AgeStage", "ADULT");
              tag.putDouble("Development", 1);
              a.lifeHistoryState().load(tag);
              return "OK";
            }));
    list.add(
        action(
            "kill",
            "Kill",
            true,
            x -> x.subject instanceof net.minecraft.world.entity.LivingEntity,
            (x, p) -> {
              var a = (net.minecraft.world.entity.LivingEntity) x.subject;
              a.hurt(a.damageSources().genericKill(), Float.MAX_VALUE);
              return "OK";
            }));
    list.add(
        action(
            "delete_colony",
            "Delete Colony",
            true,
            x -> x.subject instanceof SessileOrganism,
            (x, p) -> {
              return x.anchor.biology.die(((SessileOrganism) x.subject).id) ? "OK" : "UNAVAILABLE";
            }));
    list.add(
        action(
            "phenotype",
            "Body Phenotype Override",
            false,
            x -> x.subject instanceof ArticulatedBody,
            (x, p) -> {
              if (!p.has("value")
                  || !p.get("value").isJsonPrimitive()
                  || !p.get("value").getAsJsonPrimitive().isNumber()) return "INVALID_VARIANT";
              double raw = p.get("value").getAsDouble();
              if (!Double.isFinite(raw)
                  || raw != Math.rint(raw)
                  || raw < 0
                  || raw
                      > (((ArticulatedBody) x.subject).morph()
                              == com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB
                          ? 25
                          : 3)) return "INVALID_VARIANT";
              int n = (int) raw;
              ((ArticulatedBody) x.subject).debugPhenotypeOverride = n;
              return "OK";
            }));
    list.add(
        action(
            "clear_phenotype",
            "Clear Override",
            false,
            x -> x.subject instanceof ArticulatedBody a && a.debugPhenotypeOverride >= 0,
            (x, p) -> {
              ((ArticulatedBody) x.subject).debugPhenotypeOverride = -1;
              return "OK";
            }));
    list.add(
        action(
            "apply_genome",
            "Apply Genome",
            true,
            x -> ShoreWorkspace.genetic(x.subject) != null,
            (x, p) -> {
              Genome17 next;
              try {
                next =
                    com.taremon.anchorlib.biology.inspection.GenomeInspectorCodec.validatedAlleles(
                        p.has("alleles") && p.get("alleles").isJsonArray()
                            ? p.getAsJsonArray("alleles")
                            : null);
              } catch (RuntimeException error) {
                return "INVALID_GENOME";
              }
              var g = ShoreWorkspace.genetic(x.subject);
              var old = g.genome();
              g.set(next);
              var changed = new StringBuilder();
              for (var locus : Genome17.Locus.values())
                if (old.value(locus) != next.value(locus))
                  changed.append(
                      String.format(
                          java.util.Locale.ROOT,
                          "%02d: %s → %s; ",
                          locus.ordinal() + 1,
                          old.allele(locus),
                          next.allele(locus)));
              var s = x.anchor == null ? null : x.anchor.observations.subjects.get(x.id);
              if (s != null && !changed.isEmpty())
                ShoreObservations.event(
                    x.anchor, s, "GENOME_EDITED", changed.toString(), true, false);
              return "OK";
            }));
    for (var environmental :
        com.taremon.anchorlib.environmentmodule.EnvironmentInspection.actions())
      list.add(
          new DebugAction<>(
              environmental.id(),
              environmental.label(),
              environmental.category(),
              x -> x.subject instanceof EcosystemData.Anchor,
              environmental.confirmation(),
              environmental.parameters(),
              (x, p) -> environmental.run(x.anchor, p, true)));

    return DebugAction.available(list, c);
  }

  public static String execute(Context c, String id, JsonObject args, boolean confirmed) {
    var action = actions(c).stream().filter(a -> a.id().equals(id)).findFirst();
    if (action.isEmpty()) return "UNAVAILABLE";
    String result = action.get().run(c, args, confirmed);
    if (result.equals("OK") && c.subject instanceof EcosystemData.Anchor) {
      EcosystemData.get(c.level).setDirty();
      com.taremon.anchorlib.environmentmodule.sky.LocalSunNetwork.synchronize(c.level);
    }
    if (result.equals("OK") && c.anchor != null && !id.equals("apply_genome")) {
      var s = c.anchor.observations.subjects.get(c.id);
      if (s != null)
        ShoreObservations.event(
            c.anchor, s, "OBSERVER_INTERVENTION", action.get().label(), true, false);
    }
    return result;
  }

  private ShoreDebug() {}
}
