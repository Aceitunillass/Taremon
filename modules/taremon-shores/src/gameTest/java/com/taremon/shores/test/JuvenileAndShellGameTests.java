package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.inspection.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.phys.Vec3;

@GameTestHolder("taremon_juvenile_qa")
@PrefixGameTestTemplate(false)
public final class JuvenileAndShellGameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void debugCompleteUrchinShellOutsideAnchorHasNoObservationNullDereference(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var l = h.getLevel();
    var e = ShoreContent.CREATURES.get(ShoreMorph.URCHIN).get().create(l);
    e.setNoAi(true);
    e.setPos(Vec3.atBottomCenterOf(a.pos.above(12)));
    l.addFreshEntity(e);
    var context = new ShoreDebug.Context(l, null, e, e.getUUID());
    var result =
        ShoreDebug.execute(context, "complete_shell", new com.google.gson.JsonObject(), false);
    h.assertTrue(
        "OK".equals(result),
        "Complete shell works with no Anchor; result="
            + result
            + " shell="
            + e.shellId
            + " life="
            + e.lifeHistory.stage());
    h.assertTrue(
        e.shell() != null
            && e.shell().step() == e.shell().total()
            && e.shell().ownerId() == e.getId(),
        "A complete owned shell exists");
    h.assertTrue(
        !ShoreWorkspace.overview(l, null, e.getUUID()).toString().isEmpty(),
        "The individual inspector can serialize its shell without an Anchor");
    var tag = new net.minecraft.nbt.CompoundTag();
    e.shell().saveWithoutId(tag);
    var restored = ShoreContent.SHELL.get().create(l);
    restored.load(tag);
    h.assertTrue(restored.step() == e.shell().total(), "Completed shell roundtrips NBT");
    try (var in =
        JuvenileAndShellGameTests.class.getResourceAsStream(
            "/assets/taremon_shores/shell_growth/sea_urchin.json")) {
      var data =
          com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in))
              .getAsJsonObject();
      int first = data.getAsJsonArray("legacy_sources").get(0).getAsInt();
      var mask = new java.util.BitSet();
      mask.set(first);
      tag.putInt("GrowthTotal", 2016);
      tag.putInt("Step", 2016);
      tag.putLongArray("RemovedVoxels", mask.toLongArray());
      restored.load(tag);
      h.assertTrue(
          restored.complete() && !restored.fragmentPresent(0),
          "Old urchin damage migrates by geometry without an oversized-mask crash");
    } catch (java.io.IOException ex) {
      throw new RuntimeException(ex);
    }
    e.shell().discard();
    e.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void everyMiniEggCreatesAnActualJuvenileWithoutReplacingAdultEggs(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var l = h.getLevel();
    int count = 0;
    for (var item : BuiltInRegistries.ITEM)
      if (item instanceof BabySpawnItem egg) {
        var e = egg.createBaby(l);
        h.assertTrue(e != null, "Mini egg has an entity factory");
        e.setPos(Vec3.atBottomCenterOf(a.pos.above(12)));
        h.assertTrue(
            ManualSpawnPlacement.add(l, e),
            "Juvenile may be introduced in loaded air: " + BuiltInRegistries.ITEM.getKey(item));
        boolean baby =
            e instanceof com.taremon.shores.entity.ArticulatedBody c
                ? c.babyVisual()
                : e instanceof com.taremon.shores.fauna.MetabolicBody n
                    ? n.baby()
                    : e instanceof com.taremon.shores.entity.FlightBody g
                        ? g.baby()
                        : e instanceof com.taremon.shores.entity.ModularBody c
                            ? c.baby()
                            : e instanceof com.taremon.shores.entity.PorousBody s
                                && s.lifeMode() == 1;
        h.assertTrue(
            baby,
            "Mini egg creates newborn state, not an adult: " + BuiltInRegistries.ITEM.getKey(item));
        e.discard();
        var inside = egg.createBaby(l);
        inside.setPos(Vec3.atBottomCenterOf(a.pos).add(0, .1, 0));
        h.assertTrue(ManualSpawnPlacement.add(l, inside), "Mini egg works inside an Anchor");
        h.assertTrue(
            inside instanceof com.taremon.anchorlib.ecology.EcologicalParticipant participant
                && a.id.equals(participant.anchorId()),
            "Every juvenile joins the real Anchor, including planulae and sponge propagules");
        inside.discard();
        count++;
      }
    h.assertTrue(count == 33, "One mini egg per available animal morph");
    h.assertTrue(
        com.taremon.shores.ShoreCreativeTab.items().stream()
                .filter(item -> item instanceof BabySpawnItem)
                .count()
            == 33,
        "All 33 mini eggs are actually exposed in the creative tab");
    for (var type : ShoreContent.CREATURES.values())
      h.assertTrue(
          net.minecraft.world.item.SpawnEggItem.byId(type.get()) instanceof CoastalSpawnEgg,
          "Adult egg mapping stays valid");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void whaleSpongeIsVisibleSkinHostedAndFollowsAllYawAngles(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var l = h.getLevel();
    TerrainFixture.ready(l, a);
    var w = Prerelease01GameTests.whale(h, a);
    w.setNoAi(true);
    h.assertTrue(SkinColonies.introduceSponge(l, w), "Whale accepts a real sponge on its skin");
    var s =
        l
            .getEntitiesOfClass(
                com.taremon.shores.entity.PorousBody.class, w.getBoundingBox().inflate(3))
            .stream()
            .filter(v -> w.getUUID().equals(v.cycle.host))
            .findFirst()
            .orElseThrow();
    for (float yaw : new float[] {0, 45, 90, 180, 270}) {
      w.setYRot(yaw);
      w.setPos(w.position().add(.1, 0, .1));
      h.assertTrue(SkinColonies.followSponge(s), "Skin attachment follows");
      s.syncLifeMode();
      h.assertTrue(s.skinHosted(), "Skin colony is not hidden as a shell-boring sponge");
      h.assertTrue(
          s.position().distanceToSqr(SkinColonies.point(w, w.socket(s.cycle.reefSocket))) < 1e-12,
          "Sponge remains on the actual dorsal socket");
    }
    s.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void shoreCrabEggPlacesAnAttachedRiderOnTheActualDorsalSurface(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var l = h.getLevel();
    var w = Prerelease01GameTests.whale(h, a);
    w.setNoAi(true);
    var egg =
        (com.taremon.shores.fauna.SafeFaunaSpawnEgg)
            net.minecraft.world.item.SpawnEggItem.byId(
                ShoreContent.FAUNA.get(com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB).get());
    h.assertTrue(
        egg.placeOnWhale(l, w, new net.minecraft.world.item.ItemStack(egg)),
        "Creative crab egg boards a whale without a separate route");
    var crab =
        l
            .getEntitiesOfClass(
                com.taremon.shores.fauna.BenthicBody.class, w.getBoundingBox().inflate(2))
            .stream()
            .filter(e -> SkinColonies.attachedTo(e, w))
            .findFirst()
            .orElseThrow();
    w.setYRot(90);
    w.setPos(w.position().add(.02, 0, 0));
    Reef327GameTests.call(crab, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        SkinColonies.attachedTo(crab, w), "Ordinary quiet riding remains attached after a turn");
    h.assertTrue(crab.getY() > w.getY() + 1.5, "Crab is on top, not buried in the whale");
    crab.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }
}
