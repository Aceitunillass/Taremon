package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.UtilityEngine;
import java.util.*;

/** Three logical systems share one sample and produce one resolution; no world work or threads. */
public final class BrainPipeline {
  @FunctionalInterface
  public interface InstinctController { InstinctSignals assess(DecisionContext context); }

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
  private final ActionArbiter arbiter = new ActionArbiter();

  public BrainPipeline(InstinctController instinct, DeliberativeBrain deliberative, BehaviorModulator subconscious) {
    this.instinct = Objects.requireNonNull(instinct);
    this.deliberative = Objects.requireNonNull(deliberative);
    this.subconscious = Objects.requireNonNull(subconscious);
  }

  public ActionArbiter.Resolution decide(DecisionContext context, UtilityEngine.Policy policy) {
    var signals = Objects.requireNonNull(instinct.assess(context));
    var proposals = deliberative.propose(context, signals);
    var modulated = new ArrayList<ActionArbiter.Proposal>(proposals.size());
    for (var proposal : proposals)
      modulated.add(proposal.modulated(subconscious.modulate(context, signals, proposal)));
    return arbiter.resolve(context, signals, modulated, policy);
  }
}
