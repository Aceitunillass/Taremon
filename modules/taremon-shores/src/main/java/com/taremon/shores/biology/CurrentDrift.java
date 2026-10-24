package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.environment.FlowResponse;
import com.taremon.anchorlib.environment.FlowVector;
import net.minecraft.world.phys.Vec3;

/** Shared passive drift / paid current compensation, using the existing FlowResponse. */
public final class CurrentDrift {
  public static FlowResponse.Traits traits(boolean swimming) {
    return new FlowResponse.Traits(1, .8, swimming ? .65 : 0);
  }

  public static double effort(Vec3 propulsion, FlowVector flow, double rate) {
    if (propulsion.lengthSqr() < 1e-12 || rate <= 0) return 0;
    var traits = traits(true);
    var effect = FlowResponse.evaluate(traits, propulsion.x, propulsion.y, propulsion.z, flow);
    return propulsion.length() * effect.energy()
        + flow.strength() * .025 * traits.susceptibility() * traits.compensation() * rate;
  }

  private CurrentDrift() {}
}
