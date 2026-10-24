package com.taremon.shores.biology;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.biology.environment.ConservativeTransport;
import com.taremon.anchorlib.environmentmodule.sky.SolarClimate;
import java.nio.file.*;
import com.google.gson.*;
/** Real production cell kernels + production conservative transport. Not live Minecraft FPS. */
public final class PlanktonWeekBenchmark {
 public static void main(String[] args)throws Exception{
  String scenario=args.length>0?args[0]:"regular";int days=args.length>1?Integer.parseInt(args[1]):7;
  boolean before=Boolean.getBoolean("taremon.benchmarkBefore");int speed=scenario.equals("accelerated")?3:1;boolean dark=scenario.equals("dark"),adverse=scenario.equals("adverse");
  var geometry=AnchorGeometry.CUBE_75;var topology=AnchorTopology.of(geometry);int n=geometry.cellCount();var cells=new CellResources[n];double[] last=new double[n];
  for(int i=0;i<n;i++){var c=cells[i]=new CellResources(i+1);c.known=c.aquatic=c.oxygenKnown=true;if(!before)c.initializeWater(27);if(adverse)c.oxygen=.45;}
  int seed=geometry.index(CellKey3D.pack(adverse?-12:0,12,adverse?-12:0));cells[seed].phyto=20;cells[seed].zoo=8;
  var resource=CellResources.Resource.values();var pools=new ConservativeTransport.Pools(){long world;public int activeCount(){return n;}public int activeIndex(int c){return c;}public boolean aquatic(int i){return i>=0&&i<n;}public int neighbor(int i,int f){return topology.neighbor(i,f);}public double amount(int i,int q){return cells[i].amount(resource[q]);}public double flow(int i,int axis){return 0;}public boolean settling(){return true;}public long worldTick(){return world;}public double dispersion(int i){return BiologyRates.get("passive_dispersion");}public double factor(int q){return 1;}public double advectionRate(){return .6;}public double maxOutflow(){return .9;}public int workLimit(){return 640*speed;}public double maxStep(){return Double.POSITIVE_INFINITY;}public long minimumWorldPeriod(){return 1;}public double transfer(int from,int to,int q,double mass){if(q<2){double held=cells[from].amount(resource[q]);return held>0?PlanktonMigration.transfer(cells[from],cells[to],q==1,Math.min(mass,held)/held):0;}var r=resource[q];double paid=cells[from].take(r,mass);cells[to].add(r,paid);return paid;}};
  var solver=new ConservativeTransport(n);int cursor=0;double initial=0,maxError=0,fixation=0;for(var c:cells)initial+=c.mass();long begin=System.nanoTime();var daily=new JsonArray();int until=days*5600,worlds=(until+speed-1)/speed;
  for(int world=0;world<=worlds;world++){int ticks=Math.min(until,world*speed);pools.world=world;
   for(int work=0;work<160;work++){int i=cursor;cursor=(cursor+1)%n;double dt=ticks-last[i];last[i]=ticks;if(dt<=0)continue;long key=geometry.keyAtIndex(i);double depth=(12-CellKey3D.y(key))*3;double progress=(ticks%5600)/5600.;double daylight=SolarClimate.daylight(progress,.55);double light=dark?0:(adverse?.35:.8)*daylight*Math.exp(-.03*depth*9.5/12);var phase=SolarClimate.phase(progress,.55);cells[i].advance(dt,true,Math.min(1,depth/75),.5,light,phase);fixation+=cells[i].phytoFlux.externalFixation;}
   solver.tick(ticks,true,pools,pools.workLimit());
   if(world%100==0||world==worlds){double mass=0;for(var c:cells)mass+=c.mass();maxError=Math.max(maxError,Math.abs(mass-initial-fixation));if(world==worlds||ticks>0&&ticks%5600<speed){var point=summary(cells);point.addProperty("simulationTicks",ticks);daily.add(point);System.out.println(point);}}
  }
  var result=summary(cells);result.addProperty("scenario",scenario);result.addProperty("days",days);result.addProperty("cells",n);result.addProperty("initialMass",initial);result.addProperty("externalFixation",fixation);result.addProperty("maxMassError",maxError);result.addProperty("transportCycles",solver.cycles());result.addProperty("wallSeconds",(System.nanoTime()-begin)/1e9);result.add("daily",daily);Path p=Path.of("build/validation/week/"+(before?"before_":"")+scenario+"_"+days+".json");Files.createDirectories(p.getParent());Files.writeString(p,new GsonBuilder().setPrettyPrinting().create().toJson(result));System.out.println("RESULT "+result);
  if(maxError>1e-5)throw new AssertionError("Mass balance drift "+maxError);
  if(!before&&days==7&&!dark&&result.get("bothCoverage").getAsDouble()< (adverse?.25:.99))throw new AssertionError("Insufficient paid living coverage");
 }
 static JsonObject summary(CellResources[] cells){double p=0,z=0,d=0,a=0,o=0;int pc=0,zc=0,both=0;for(var c:cells){p+=c.phyto;z+=c.zoo;d+=c.detritus;a+=c.abiotic;o+=c.oxygen;if(c.phyto>=.1)pc++;if(c.zoo>=.02)zc++;if(c.phyto>=.1&&c.zoo>=.02)both++;}var j=new JsonObject();j.addProperty("phyto",p);j.addProperty("zoo",z);j.addProperty("detritus",d);j.addProperty("abiotic",a);j.addProperty("totalMass",p+z+d+a);j.addProperty("oxygenMean",o/cells.length);j.addProperty("phytoCoverage",pc/(double)cells.length);j.addProperty("zooCoverage",zc/(double)cells.length);j.addProperty("bothCoverage",both/(double)cells.length);return j;}
}
