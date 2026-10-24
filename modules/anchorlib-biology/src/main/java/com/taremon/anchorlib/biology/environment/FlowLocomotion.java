package com.taremon.anchorlib.biology.environment;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.environment.FlowVector;
import com.taremon.anchorlib.environmentmodule.field.MarineEnvironment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.google.gson.JsonObject;

/** Generic movement modifier; keeps the existing target, controller and Utility selection. */
public final class FlowLocomotion {
  public static FlowVector sample(Entity e, MarineEnvironment env, LocomotionMode mode) {
    if (env == null || !env.grid().containsWorld(e.getX(), e.getY(), e.getZ()))
      return FlowVector.ZERO;
    var c = env.cached(env.grid().cellAt(e.getX(), e.getY(), e.getZ()));
    return mode == LocomotionMode.AERIAL
        ? c.airFlow()
        : mode == LocomotionMode.AQUATIC || mode == LocomotionMode.BENTHIC_CRAWL
            ? c.fluidFlow()
            : FlowVector.ZERO;
  }

  public static FlowResponse.Effect effect(
      Entity e, BiologicalOrganism b, MarineEnvironment env, Vec3 desired) {
    var mode = b.currentLocomotionMode();
    var flow = sample(e, env, mode);
    return flow.strength() == 0
        ? FlowResponse.NEUTRAL
        : FlowResponse.evaluate(b.flowTraits(mode), desired.x, desired.y, desired.z, flow);
  }

  public static Vec3 motion(
      Entity e, BiologicalOrganism b, MarineEnvironment env, Vec3 planned, double dt) {
    var flow = sample(e, env, b.currentLocomotionMode());
    if (flow.strength() == 0) return planned;
    planned = route(b, flow, planned);
    var f = effect(e, b, env, planned);
    return planned.scale(f.speed()).add(f.driftX() * dt, f.driftY() * dt, f.driftZ() * dt);
  }

  public static Vec3 route(BiologicalOrganism b, FlowVector flow, Vec3 toward) {
    if (flow.strength() == 0) return toward;
    var trait = b.flowTraits(b.currentLocomotionMode());
    if (trait.useSkill() < .5 || toward.horizontalDistanceSqr() < 1e-8) return toward;
    Vec3 normal = toward.normalize(), lateral = new Vec3(-normal.z, 0, normal.x);
    Vec3 best = normal;
    double score = FlowResponse.routeBonus(trait, normal.x, normal.y, normal.z, flow);
    for (int sign : new int[] {-1, 1}) {
      Vec3 choice = normal.add(lateral.scale(sign * .18)).normalize();
      double benefit = FlowResponse.routeBonus(trait, choice.x, choice.y, choice.z, flow) - .025;
      if (benefit > score) {
        score = benefit;
        best = choice;
      }
    }
    return best.scale(toward.length());
  }

  public static JsonObject diagnostics(Entity e, BiologicalOrganism b, MarineEnvironment env) {
    var mode = b.currentLocomotionMode();
    var t = b.flowTraits(mode);
    var f = effect(e, b, env, e.getDeltaMovement());
    var o = new JsonObject();
    o.addProperty("susceptibility", t.susceptibility());
    o.addProperty("flowUseSkill", t.useSkill());
    o.addProperty("compensation", t.compensation());
    o.addProperty("alignment", f.alignment());
    o.addProperty("speedModifier", f.speed());
    o.addProperty("energyModifier", f.energy());
    o.addProperty("driftX", f.driftX());
    o.addProperty("driftY", f.driftY());
    o.addProperty("driftZ", f.driftZ());
    return o;
  }

  /** Compensate drift within the real available stroke; strong currents still carry away. */
  public static Vec3 approach(Vec3 displacement, Vec3 drift, double maximumStroke) {
    var stroke=displacement.subtract(drift);double length=stroke.length();
    if(length>maximumStroke&&length>0)stroke=stroke.scale(Math.max(0,maximumStroke)/length);
    return stroke.add(drift);
  }
  private FlowLocomotion() {}
}
