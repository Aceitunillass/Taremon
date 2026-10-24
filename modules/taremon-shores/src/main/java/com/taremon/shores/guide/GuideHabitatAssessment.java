package com.taremon.shores.guide;

import com.taremon.anchorlib.identity.Morph;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import java.util.*;

/** Reference adult, not an individual's perception, memories or route assessment.
 * Unknown inputs remain unknown. A partial result must never be shown as a complete percentage. */
public final class GuideHabitatAssessment {
  public record Local(HabitatProfiles.Inputs environment, boolean water, boolean support,
      boolean oxygenKnown, boolean clearance, double immersion, double visiblePrey,
      double gullForaging) {}
  public record Assessment(HabitatProfiles.Result result, Set<String> missing) {
    public boolean complete() { return missing.isEmpty(); }
  }
  private static HabitatProfiles.Result result(double score) {
    return new HabitatProfiles.Result(score,"", "",Map.of());
  }
  public static Assessment evaluate(Morph morph, Local local, GeneticProfile genes) {
    var i=local.environment();
    var missing=new LinkedHashSet<String>();
    boolean gull=morph.id().equals("taremon_shores:gull");
    boolean whale=morph==FaunaMorph.BLUE_WHALE;
    boolean sponge=morph.id().equals("taremon_shores:boring_sponge");
    boolean coral=morph.id().equals("taremon_shores:branching_coral_prototype");
    if (!(morph instanceof ShoreMorph || morph instanceof FaunaMorph ||
          morph instanceof CnidarianMorph || morph instanceof AlgalMorph || gull || sponge || coral))
      return new Assessment(result(0),Set.of("no complete habitat profile in simulation"));
    finite(missing,"temperature",i.temperature());
    if (!gull) {
      if (!i.available()) missing.add("cell resources");
      if (!whale && !local.oxygenKnown()) missing.add("oxygen");
      finite(missing,"salinity",i.salinity());
      if (!whale) finite(missing,"oxygen",i.oxygen());
      finite(missing,"depth",i.waterDepthMetres());

      if (!sponge) finite(missing,"light",i.light());
      if (!(morph instanceof AlgalMorph) && !coral && !sponge)
        finite(missing,"moisture",i.moisture());
    }
    if (gull) {
      // Decisive physical exclusions do not need a food survey.
      if (!local.clearance() || local.water() && local.immersion()>.55)
        return new Assessment(new HabitatProfiles.Result(0,"water/space",
            "submerged or body clearance blocked",Map.of()),Set.of());
      if (local.water()) finite(missing,"immersion",local.immersion());
      finite(missing,"accessible prey",local.gullForaging());
    }
    if (morph instanceof ShoreMorph s) {
      for (var food:LocalFeeding.Food.values())
        if (LocalFeeding.preference(s,food)>0) resource(missing,food,i);
      if (LocalFeeding.preyPreference(s)>0) finite(missing,"accessible prey",local.visiblePrey());
      if (s.bivalve() || s.shrimp() || s==ShoreMorph.HERMIT_CRAB || s==ShoreMorph.SEA_SLUG)
        finite(missing,"living cover",i.anemoneStructure());
    }
    if (morph instanceof CnidarianMorph) finite(missing,"zooplankton",i.prey());
    if (morph instanceof AlgalMorph || coral) finite(missing,"minerals",i.abiotic());
    if (sponge) { finite(missing,"detritus",i.detritus()); finite(missing,"minerals",i.abiotic()); }
    if (morph instanceof FaunaMorph f) {
      for (var food:LocalFeeding.Food.values())
        if (LocalFeeding.plan(f,food)!=null) resource(missing,food,i);
      if (f==FaunaMorph.SHORE_CRAB || f==FaunaMorph.SEAHORSE)
        finite(missing,"living cover",i.anemoneStructure());
      if (f==FaunaMorph.SEA_STAR || f==FaunaMorph.STINGRAY || f.hagfish() ||
          f==FaunaMorph.FORAGER_FISH || f==FaunaMorph.BLUE_WHALE ||
          f==FaunaMorph.SHORE_CRAB || f==FaunaMorph.SEAHORSE)
        finite(missing,"accessible prey / carrion",local.visiblePrey());
    }
    if (!missing.isEmpty()) return new Assessment(result(0),Collections.unmodifiableSet(missing));
    HabitatProfiles.Result value;
    if (morph instanceof ShoreMorph s) {
      double prey = s==ShoreMorph.PRAWN || s==ShoreMorph.SEA_SLUG ? i.prey() :
          LocalFeeding.preyPreference(s)>0 ? local.visiblePrey() : 0;
      var shore=new HabitatProfiles.Inputs(true,i.temperature(),i.moisture(),i.depthLight(),
          i.salinity(),i.oxygen(),i.substrate(),i.phyto(),i.macroalgae(),i.detritus(),i.abiotic(),
          prey,i.light(),i.coralStructure(),Double.isFinite(i.anemoneStructure())?i.anemoneStructure():0,
          i.waterDepthMetres());
      value=HabitatProfiles.evaluate(s,HabitatProfiles.Context.ADULT,shore,genes);
    } else if (morph instanceof FaunaMorph f)
      value=FaunaHabitat.evaluate(f,HabitatProfiles.Context.ADULT,i,genes,
          Double.isFinite(local.visiblePrey())?local.visiblePrey():0);
    else if (morph instanceof CnidarianMorph cn) {
      var r=CnidarianHabitat.evaluate(cn,cn==CnidarianMorph.JELLYFISH,
          new CnidarianHabitat.Inputs(true,i.temperature(),i.moisture(),i.oxygen(),i.salinity(),
              i.depthLight(),i.light(),i.prey(),CnidarianHabitat.support(cn,i.substrate()),
              i.waterDepthMetres()),genes);
      value=new HabitatProfiles.Result(r.score(),r.limiting(),r.hardGate(),r.factors());
    } else if (gull)
      value=HabitatProfiles.gull(HabitatProfiles.Context.ADULT,
          new HabitatProfiles.GullInputs(true,i.temperature(),!local.water(),local.support(),
              local.clearance(),local.gullForaging(),0,local.immersion(),0,false),genes);
    else if (sponge) {
      var r=SpongeHabitat.evaluate(true,local.water(),true,i.temperature(),i.waterDepthMetres(),
          i.salinity(),i.oxygen(),i.detritus(),i.abiotic(),genes);
      value=new HabitatProfiles.Result(r.score(),r.limiting(),r.hardGate(),r.factors());
    } else
      value=result(SettlementHabitat.physicalScore(coral?SessileOrganism.Kind.CORAL:
          SessileOrganism.Kind.MACROALGAE, morph instanceof AlgalMorph a?a:AlgalMorph.ULVA,
          local.water(),local.support(),i.temperature(),i.waterDepthMetres(),i.salinity(),
          i.oxygen(),i.abiotic(),i.light()));
    return new Assessment(value,Set.of());
  }
  private static void resource(Set<String> missing,LocalFeeding.Food food,HabitatProfiles.Inputs i) {
    finite(missing,food.name().toLowerCase(java.util.Locale.ROOT),switch(food) {
      case PHYTOPLANKTON -> i.phyto(); case ZOOPLANKTON -> i.prey();
      case MACROALGAE -> i.macroalgae(); case DETRITUS -> i.detritus(); });
  }
  private static void finite(Set<String> missing,String name,double value) {
    if (!Double.isFinite(value)) missing.add(name);
  }
  private GuideHabitatAssessment() {}
}
