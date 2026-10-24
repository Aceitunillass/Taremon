package com.taremon.anchorlib.psychology;

public final class ExperienceMemory {
  private final java.util.Set<MemoryKey> reported = new java.util.HashSet<>();
  private long inspectionRevision;
  private long prunedAt = Long.MIN_VALUE;

  public boolean contains(MemoryKey key) {
    return memories.containsKey(key);
  }

  public int size() {
    return memories.size();
  }

  public long inspectionRevision() {
    return inspectionRevision;
  }

  private final java.util.LinkedHashMap<MemoryKey, LearnedAssociation> memories =
      new java.util.LinkedHashMap<>();
  private final int capacity;
  private final MemoryDecayPolicy decay;

  public ExperienceMemory(int capacity, MemoryDecayPolicy decay) {
    if (capacity <= 0) throw new IllegalArgumentException("capacity");
    this.capacity = capacity;
    this.decay = java.util.Objects.requireNonNull(decay);
  }

  public void observe(ExperienceEvent event, LearningRule rule) {
    if (event.simulationTime() < prunedAt) prunedAt = Long.MIN_VALUE;
    reported.remove(event.key());
    inspectionRevision++;
    var old = memories.remove(event.key());
    double value =
        old == null
            ? 0
            : old.strength().value() * decay.retained(event.simulationTime() - old.lastTime());
    var learned = rule.learn(value, event);
    memories.put(
        event.key(),
        new LearnedAssociation(
            event.key(),
            learned,
            event.simulationTime(),
            old == null ? 1 : old.observations() + 1));
    while (memories.size() > capacity) {
      var weakest =
          memories.values().stream()
              .min(
                  java.util.Comparator.comparingDouble(
                          (LearnedAssociation a) -> Math.abs(a.strength().value()))
                      .thenComparingLong(LearnedAssociation::lastTime))
              .orElseThrow();
      memories.remove(weakest.key());
      reported.remove(weakest.key());
    }
  }

  public void hear(LearnedAssociation source, double strength) {
    if (!Double.isFinite(strength) || Math.abs(strength) < .0001) return;
    var old = memories.get(source.key());
    if (old != null
        && (!reported.contains(source.key())
            || Math.abs(old.strength().value()) >= Math.abs(strength))) return;
    observe(
        new ExperienceEvent(source.key(), new MemoryStrength(strength), source.lastTime()),
        (v, e) -> e.outcome());
    // Weak hearsay can be evicted by observe before it returns. Index retained memories only.
    if (memories.containsKey(source.key())) reported.add(source.key());
  }

  public boolean reported(MemoryKey key) {
    return reported.contains(key);
  }

  public void forget(MemoryKey key) {
    if (memories.remove(key) != null) inspectionRevision++;
    reported.remove(key);
  }

  public void prune(long now) {
    if (prunedAt == now) return;
    prunedAt = now;
    int before = memories.size();
    memories
        .entrySet()
        .removeIf(
            e ->
                now - e.getValue().lastTime() > 2400
                    && Math.abs(
                            e.getValue().strength().value()
                                * decay.retained(now - e.getValue().lastTime()))
                        < .03);
    reported.retainAll(memories.keySet());
    if (before != memories.size()) inspectionRevision++;
  }

  public double strength(MemoryKey key, long now) {
    prune(now);
    var m = memories.get(key);
    return m == null ? 0 : m.strength().value() * decay.retained(now - m.lastTime());
  }

  public double inspectionStrength(MemoryKey key, long now) {
    var m = memories.get(key);
    return m == null ? 0 : m.strength().value() * decay.retained(now - m.lastTime());
  }

  public java.util.List<LearnedAssociation> entries() {
    return java.util.List.copyOf(memories.values());
  }

  public net.minecraft.nbt.CompoundTag save() {
    var t = new net.minecraft.nbt.CompoundTag();
    t.putInt("Version", 1);
    var list = new net.minecraft.nbt.ListTag();
    for (var m : memories.values()) {
      var e = new net.minecraft.nbt.CompoundTag();
      e.putString("Type", m.key().type());
      e.putString("Subject", m.key().subject());
      e.putDouble("Strength", m.strength().value());
      e.putLong("Time", m.lastTime());
      e.putInt("Observations", m.observations());
      e.putBoolean("Reported", reported.contains(m.key()));
      list.add(e);
    }
    t.put("Memories", list);
    return t;
  }

  public void load(net.minecraft.nbt.CompoundTag t) {
    prunedAt = Long.MIN_VALUE;
    inspectionRevision++;
    memories.clear();
    reported.clear();
    if (t.getInt("Version") != 1) return;
    var list = t.getList("Memories", 10);
    for (int i = 0; i < Math.min(capacity, list.size()); i++) {
      var e = list.getCompound(i);
      var key = new MemoryKey(e.getString("Type"), e.getString("Subject"));
      memories.put(
          key,
          new LearnedAssociation(
              key,
              new MemoryStrength(e.getDouble("Strength")),
              Math.max(0, e.getLong("Time")),
              Math.max(1, e.getInt("Observations"))));
      if (e.getBoolean("Reported")) reported.add(key);
    }
  }
}
