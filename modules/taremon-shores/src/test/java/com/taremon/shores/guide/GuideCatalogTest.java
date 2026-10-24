package com.taremon.shores.guide;

import static org.junit.jupiter.api.Assertions.*;

import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class GuideCatalogTest {
  @Test
  void registryAndSpritesCoverEveryMorph() {
    assertEquals(85, GuideCatalog.ENTRIES.size());
    var sprites = new HashSet<Integer>();
    for (var e : GuideCatalog.ENTRIES.values()) {
      assertTrue(sprites.add(e.sprite()));
      assertNotNull(e.morph());
    }
    for (var m : ShoreMorph.values()) assertNotNull(GuideCatalog.entry(m.id().split(":")[1]));
    for (var m : FaunaMorph.values()) assertNotNull(GuideCatalog.entry(m.key()));
  }

  @Test
  void toleranceUsesActualSolverProfile() {
    var a = GuideCatalog.article("mantis_shrimp", Set.of());
    var r = a.getAsJsonArray("ranges").get(0).getAsJsonObject();
    var actual = EnvironmentalNiche.of("MANTIS_SHRIMP").temperatureC();
    assertEquals(actual.minimum(), r.get("minimum").getAsDouble());
    assertEquals(actual.preferredHigh(), r.get("high").getAsDouble());
  }

  @Test
  void resourceDietsFollowStageSpecificPlans() {
    for (var m : ShoreMorph.values())
      for (boolean young : new boolean[] {false, true}) {
        var e = GuideCatalog.entry(m.id().split(":")[1] + (young ? "/young" : ""));
        for (var food : LocalFeeding.Food.values()) {
          String link =
              switch (food) {
                case PHYTOPLANKTON -> "phytoplankton";
                case ZOOPLANKTON -> "zooplankton";
                case DETRITUS -> "term:detritus";
                case MACROALGAE -> "ulva";
              };
          assertEquals(
              LocalFeeding.plan(m, young, food) != null,
              GuideCatalog.foods(e).contains(link),
              m + " " + young + " " + food);
        }
      }
  }

  @Test
  void readingDoesNotUnlockAndPhenotypesShareBaseSprite() {
    var known = new HashSet<String>();
    var a = GuideCatalog.article("clam", known);
    assertTrue(known.isEmpty());
    for (var v : a.getAsJsonArray("phenotypes")) {
      assertFalse(v.getAsJsonObject().get("known").getAsBoolean());
      assertEquals(
          GuideCatalog.entry("clam").sprite(), v.getAsJsonObject().get("sprite").getAsInt());
    }
    var observed = GuideCatalog.article("clam/young", Set.of("clam#2"));
    assertEquals(1, observed.get("observed").getAsInt());
  }

  @Test
  void referencesResolve() {
    for (var e : GuideCatalog.ENTRIES.values())
      for (var k : GuideCatalog.foods(e))
        assertTrue(GuideCatalog.entry(k) != null || GuideCatalog.TERMS.containsKey(k), k);
  }

  @Test
  void guildNamesAndRelativesUseConsistentGroups() {
    assertEquals("Crab", GuideCatalog.guildLabel(ShoreMorph.HERMIT_CRAB));
    assertEquals("Crab", GuideCatalog.guildLabel(FaunaMorph.SHORE_CRAB));
    for (var morph :
        new ShoreMorph[] {
          ShoreMorph.CHONKY_SHRIMP, ShoreMorph.MANTIS_SHRIMP, ShoreMorph.PRAWN, ShoreMorph.CRAYFISH
        }) assertEquals("Shrimp", GuideCatalog.guildLabel(morph));
    assertEquals(ShoreGuilds.SYNGNATHID, FaunaMorph.SEAHORSE.guild());
    assertNotEquals(FaunaMorph.SHORE_CRAB.guild(), FaunaMorph.SEAHORSE.guild());
    var relatives =
        GuideCatalog.article("hermit_crab", Set.of()).getAsJsonArray("groups").toString();
    assertTrue(relatives.contains("shore_crab"));
    assertFalse(relatives.contains("seahorse"));
  }

  @Test
  void expandedArticlesHaveNoBrokenNestedLinksAndUseActualCapabilities() {
    var texts = new ArrayList<String>(GuideCatalog.TERMS.values());
    for (var e : GuideCatalog.ENTRIES.values()) {
      var article = GuideCatalog.article(e.key(), Set.of());
      for (var paragraph : article.getAsJsonArray("paragraphs")) texts.add(paragraph.getAsString());
      String prose = article.getAsJsonArray("paragraphs").toString();
      assertTrue(prose.contains(GuideCatalog.guildLabel(e.morph())), e.key());
      for (var tag :
          new com.taremon.anchorlib.biology.organism.CreatureCapabilities(e.morph().capabilities())
              .labels())
        assertTrue(
            prose.contains(tag.toLowerCase(Locale.ROOT).replace('_', ' ')), e.key() + " " + tag);
    }
    var pattern = java.util.regex.Pattern.compile("\\[\\[([^|]+)\\|");
    for (String text : texts) {
      var matcher = pattern.matcher(text);
      while (matcher.find()) {
        String target = matcher.group(1);
        assertTrue(
            GuideCatalog.TERMS.containsKey("term:" + target) || GuideCatalog.entry(target) != null,
            target);
      }
    }
  }

  @Test void speciesPagesContainSpecificBiologyAndSectionNotes() {
    var unique=new HashSet<String>();
    for(var e:GuideCatalog.ENTRIES.values()) {
      var a=GuideCatalog.article(e.key(),Set.of());
      assertFalse(a.get("habitatNotes").getAsString().isBlank());assertFalse(a.get("foodNotes").getAsString().isBlank());
      if(!e.young())assertTrue(unique.add(a.getAsJsonArray("paragraphs").get(1).getAsString()),e.key());
      assertFalse(a.has("undiscoveredBehaviours"));
    }
    assertTrue(GuideCatalog.article("murex",Set.of()).toString().contains("drill"));
    assertTrue(GuideCatalog.article("blue_whale/young",Set.of()).get("foodNotes").getAsString().contains("milk"));
  }
  @Test void allGeneHelpAndLifeModeDefinitionsExist(){for(int i=0;i<17;i++)assertTrue(GuideCatalog.TERMS.containsKey("term:gene_"+i));for(String key:List.of("marine","freshwater","aerial","terrestrial","sessile","semi_sessile","collective","colonial"))assertTrue(GuideCatalog.TERMS.containsKey("term:"+key));}
  @Test void macroalgaeUsesUlvaWithoutDeletingOtherMorphs(){var foods=GuideCatalog.foods(GuideCatalog.entry("urchin"));assertTrue(foods.contains("ulva"));assertFalse(foods.contains("fucus"));assertNotNull(GuideCatalog.entry("fucus"));assertNotNull(GuideCatalog.entry("palmaria"));}
  @Test void phenotypeArtworkIsSeparateFromBaseIconsAndDoesNotUnlock(){var a=GuideCatalog.article("clam",Set.of());for(var raw:a.getAsJsonArray("phenotypes")){var v=raw.getAsJsonObject();assertTrue(v.has("phenotypeSprite"));assertEquals(GuideCatalog.entry("clam").sprite(),v.get("sprite").getAsInt());assertFalse(v.get("known").getAsBoolean());}}

  @Test
  void discoveriesArePerPlayerAndSurviveSave() {
    var a = UUID.randomUUID();
    var b = UUID.randomUUID();
    var d = new GuideDiscoveries();
    assertTrue(d.observe(a, "clam/young", 2));
    assertFalse(d.observe(a, "clam", 2));
    assertFalse(d.observe(a, "clam", 9));
    assertTrue(d.known(b).isEmpty());
    var restored = GuideDiscoveries.load(d.save(new net.minecraft.nbt.CompoundTag(), null), null);
    assertEquals(Set.of("clam#2"), restored.known(a));
    assertTrue(restored.known(b).isEmpty());
  }
}
