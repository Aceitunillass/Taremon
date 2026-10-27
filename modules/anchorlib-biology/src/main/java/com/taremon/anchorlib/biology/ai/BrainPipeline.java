package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;
import java.util.*;

/** Three logical systems share one sample and produce one resolution; no world work or threads. */
public final class BrainPipeline {
  @FunctionalInterface
  public interface InstinctController {
    InstinctSignals assess(DecisionContext context);
    InstinctController PHYSIOLOGICAL = context -> context.observations().physiology();
  }

  @FunctionalInterface
  public interface DeliberativeBrain {
    List<ActionArbiter.Proposal> propose(DecisionContext context, InstinctSignals instincts);
  }

  @FunctionalInterface
  public interface BehaviorModulator {
    double modulate(DecisionContext context, InstinctSignals instincts, ActionArbiter.Proposal proposal);
    BehaviorModulator NONE = (context, instincts, proposal) -> 0;
  }

  private final InstinctController instinct;
  private final DeliberativeBrain deliberative;
  private final BehaviorModulator subconscious;
  private final ActionArbiter arbiter;

  public BrainPipeline(InstinctController instinct, DeliberativeBrain deliberative, BehaviorModulator subconscious) {
    this(instinct, deliberative, subconscious, BrainProfile.InfluenceCurve.REFERENCE);
  }

  public BrainPipeline(InstinctController instinct, DeliberativeBrain deliberative,
      BehaviorModulator subconscious, BrainProfile.InfluenceCurve curve) {
    this.instinct = Objects.requireNonNull(instinct);
    this.deliberative = Objects.requireNonNull(deliberative);
    this.subconscious = Objects.requireNonNull(subconscious);
    this.arbiter = new ActionArbiter(curve);
  }

  public ActionArbiter.Resolution decide(DecisionContext context, UtilityEngine.Policy policy) {
    var signals = Objects.requireNonNull(instinct.assess(context))
        .retainCriticalFrom(context.observations().physiology());
    var proposals = deliberative.propose(context, signals);
    var modulated = new ArrayList<ActionArbiter.Proposal>(proposals.size());
    for (var proposal : proposals)
      modulated.add(proposal.modulated(subconscious.modulate(context, signals, proposal)));
    return arbiter.resolve(context, signals, modulated, policy);
  }
  /** Physiology-only adapters explicitly opt out of episodic memory and deliberative scoring.
   * Their supplied gates describe physical regimes; no genome or world knowledge is invented. */
  public static ActionArbiter.Resolution minimal(BrainProfile profile, InstinctSignals physical,
      List<ActionArbiter.Proposal> proposals, UtilityEngine.Commitment current, long now) {
    if (proposals.size() > com.taremon.anchorlib.ai.DecisionBudget.MAX_PROPOSALS)
      throw new IllegalArgumentException("Minimal proposal budget exceeded");
    return new ActionArbiter().resolve(profile, physical, proposals, current, now,
        new UtilityEngine.Policy(0, 0, 0, 0, 0));
  }
}
