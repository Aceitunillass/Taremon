package com.taremon.shores.biology;
import com.taremon.shores.ecology.ShoreGuilds;
import com.taremon.shores.fauna.FaunaMorph;
public final class ReproductiveGuild {
 public static BroodRecord.Kind broodKind(FaunaMorph m) {
  var g=m.guild();
  if(g==ShoreGuilds.SYNGNATHID)return BroodRecord.Kind.SYNGNATHID;
  if(g==ShoreGuilds.CRAB)return BroodRecord.Kind.HERMIT;
  if(g==ShoreGuilds.ECHINODERM)return BroodRecord.Kind.ECHINODERM;
  if(g==ShoreGuilds.FORAGER_FISH)return BroodRecord.Kind.FISH;
  if(g==ShoreGuilds.HAGFISH)return BroodRecord.Kind.HAGFISH;
  if(g==ShoreGuilds.ZOOID)return BroodRecord.Kind.ZOOID;
  if(g==ShoreGuilds.BLUE_WHALE)return BroodRecord.Kind.WHALE;
  if(g==ShoreGuilds.STINGRAY)return BroodRecord.Kind.RAY;
  throw new IllegalArgumentException(g.id());
 }
 private ReproductiveGuild(){}
}
