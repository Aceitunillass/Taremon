package com.taremon.anchorlib.psychology;

import com.taremon.anchorlib.biology.extension.BiologyExtensions;

/** Compact event-driven optional extension. Empty organisms have no learned profile or UI tab. */
public final class PsychologyExtension implements BiologyExtensions.Extension {
  private final java.util.LinkedHashMap<java.util.UUID, ExperienceMemory> organisms =
      new java.util.LinkedHashMap<>();
  private final LearningRule learning = LearningRule.bounded(.20);
  private final java.util.Map<java.util.UUID, PlaceAffinities> places = new java.util.HashMap<>();
  private final java.util.Map<java.util.UUID, ConductLearning> conducts = new java.util.HashMap<>();
  private final java.util.Map<
          java.util.UUID, java.util.Map<String, BiologyExtensions.PlaceKnowledge>>
      knowledge = new java.util.HashMap<>();
  private final java.util.LinkedHashMap<String, Long> exchanges = new java.util.LinkedHashMap<>();
  private final java.util.Map<java.util.UUID, Long> locationRevision = new java.util.HashMap<>();
  private final java.util.Map<java.util.UUID, java.util.Map<String, BiologyExtensions.CuePlace>>
      cues = new java.util.HashMap<>();
  private final java.util.Map<java.util.UUID, java.util.Map<java.util.UUID, Long>> contacts =
      new java.util.HashMap<>();

  private static double retained(long age, long scale) {
    return Math.exp(-Math.max(0, age) / (double) scale);
  }

  public void cuePlace(java.util.UUID id, BiologyExtensions.CuePlace p) {
    locationRevision.merge(id, 1L, Long::sum);
    var map = cues.computeIfAbsent(id, k -> new java.util.LinkedHashMap<>());
    String key = p.cue() + "/" + p.target();
    map.remove(key);
    map.put(key, p);
    while (map.size() > 32) map.remove(map.keySet().iterator().next());
  }

  public double routeBias(java.util.UUID id, double x, double y, double z, long now) {
    var c = conducts.get(id);
    if (c == null) return 0;
    double best = 0;
    for (var p : cues.getOrDefault(id, java.util.Collections.emptyMap()).values()) {
      long age = now - p.when();
      if (age < 0 || age > LearningPolicy.placeMemoryTicks) continue;
      double distance =
          Math.sqrt(Math.pow(x - p.x(), 2) + Math.pow(y - p.y(), 2) + Math.pow(z - p.z(), 2));
      double v =
          c.cueValue(p.cue())
              * p.confidence()
              * retained(age, LearningPolicy.placeMemoryTicks)
              * Math.exp(-distance / 3);
      best = Math.max(best, v);
    }
    return Math.min(.30, best * .45);
  }

  private double trust(java.util.UUID id, java.util.UUID peer, long now) {
    var m = organisms.get(id);
    return m == null
        ? 1
        : Math.max(
            .1,
            1
                - .85
                    * Math.max(
                        0,
                        m.inspectionStrength(
                            new MemoryKey("ENCOUNTER_DANGER", peer.toString()), now)));
  }

  public double informationValue(
      java.util.UUID id, java.util.UUID peer, BiologyExtensions.LearningFrame f) {
    var contacted = contacts.getOrDefault(id, java.util.Collections.emptyMap()).get(peer);
    if (contacted != null && f.now() >= contacted && f.now() - contacted < 400) return 0;
    var known = knowledge.getOrDefault(id, java.util.Collections.emptyMap());
    String self =
        known.values().stream()
            .filter(p -> p.confidence() >= .99)
            .reduce((a, b) -> b)
            .map(BiologyExtensions.PlaceKnowledge::profile)
            .orElse("");
    long useful =
        known.values().stream()
            .filter(
                p ->
                    p.profile().equals(self)
                        && f.now() >= p.when()
                        && f.now() - p.when() <= LearningPolicy.placeMemoryTicks
                        && p.confidence() >= .2
                        && (f.hunger() > .5
                            ? p.food() > 0
                            : f.habitat() < 0 || p.score() > f.habitat() + .01))
            .count();
    double uncertainty = 1 / (1 + useful / 4.);
    double need = Math.max(f.hunger(), f.habitat() < 0 ? .9 : 1 - f.habitat());
    return Math.max(0, Math.min(1, need * uncertainty * trust(id, peer, f.now())));
  }

  private void contacted(java.util.UUID a, java.util.UUID b, long now) {
    var m = contacts.computeIfAbsent(a, k -> new java.util.LinkedHashMap<>());
    m.remove(b);
    m.put(b, now);
    while (m.size() > 32) m.remove(m.keySet().iterator().next());
  }

  private final java.util.Map<java.util.UUID, java.util.ArrayDeque<BiologyExtensions.PatternNotice>>
      notices = new java.util.HashMap<>();

  private void notice(java.util.UUID id, BiologyExtensions.PatternNotice n) {
    var q = notices.computeIfAbsent(id, k -> new java.util.ArrayDeque<>());
    q.addLast(n);
    while (q.size() > 32) q.removeFirst();
  }

  public java.util.List<BiologyExtensions.PatternNotice> drainPatternNotices(java.util.UUID id) {
    var q = notices.remove(id);
    return q == null ? java.util.List.of() : java.util.List.copyOf(q);
  }

  public void learningContext(java.util.UUID id, String context, long now) {
    conducts.computeIfAbsent(id, k -> new ConductLearning()).context(context, now);
  }

  private void changed(java.util.UUID id, ConductLearning c) {
    var selected = new java.util.LinkedHashMap<String, ConductLearning.Change>();
    for (var change : c.drainChanges()) {
      int n =
          change.conduct().failures() > 0 && change.outcome().matches(".*(failed|without|lost).*")
              ? change.conduct().failures()
              : change.conduct().evidence();
      if (n > 1 && (n & (n - 1)) != 0) continue;
      var old = selected.get(change.conduct().goal());
      if (old == null
          || change.conduct().evidence() > old.conduct().evidence()
          || change.conduct().evidence() == old.conduct().evidence()
              && change.conduct().steps().size() > old.conduct().steps().size())
        selected.put(change.conduct().goal(), change);
    }
    for (var change : selected.values()) {
      var v = change.conduct();
      var loc =
          knowledge.getOrDefault(id, java.util.Collections.emptyMap()).values().stream()
              .reduce((a, b) -> b)
              .orElse(null);
      if (loc != null
          && loc.confidence() >= .99
          && !change.outcome().matches(".*(failed|without|lost).*")) {
        var type =
            v.steps().contains("FEED")
                ? PlaceAffinities.Type.RESOURCE
                : v.steps().contains("SAFETY")
                    ? PlaceAffinities.Type.SHELTER
                    : v.steps().contains("NEST") ? PlaceAffinities.Type.NEST_SITE : null;
        if (type != null)
          places
              .computeIfAbsent(id, k -> new PlaceAffinities())
              .update(
                  type,
                  com.taremon.anchorlib.ai.TargetKey.parse("cell:" + loc.cell()),
                  true,
                  loc.when());
      }
      notice(
          id,
          new BiologyExtensions.PatternNotice(
              change.outcome().matches(".*(failed|without|lost).*")
                  ? "PATTERN_WEAKENED"
                  : v.evidence() == 1 ? "LEARNED_PATTERN" : "PATTERN_REINFORCED",
              id,
              id,
              v.steps(),
              v.goal(),
              v.expected(),
              v.evidence(),
              change.outcome(),
              false));
    }
  }

  public void sample(java.util.UUID id, BiologyExtensions.LearningFrame frame) {
    var c = conducts.computeIfAbsent(id, k -> new ConductLearning());
    c.sample(frame);
    changed(id, c);
  }

  private void share(
      java.util.UUID from,
      java.util.UUID to,
      ConductLearning destination,
      ConductLearning.Conduct c,
      double discount,
      boolean care,
      long sourceNow) {
    discount *=
        Math.pow(
            .5,
            Math.max(0, sourceNow - c.updated()) / (double) LearningPolicy.conductHalfLifeTicks);
    if (!destination.hear(
        c,
        discount,
        contacts.getOrDefault(to, java.util.Collections.emptyMap()).getOrDefault(from, 0L))) return;
    var n =
        new BiologyExtensions.PatternNotice(
            care ? "PATTERN_TAUGHT" : "PATTERN_SHARED",
            from,
            to,
            c.steps(),
            c.goal(),
            c.expected() * discount,
            c.evidence(),
            c.reported()
                ? "Passed on a reported pattern"
                : "Shared a pattern learned from personal experience",
            care);
    notice(from, n);
    notice(to, n);
  }

  public double fearModifier(java.util.UUID id, String subject, long now) {
    var m = organisms.get(id);
    return m == null
        ? 0
        : .8 * Math.max(0, m.strength(new MemoryKey("ENCOUNTER_DANGER", subject), now))
            - .55 * Math.max(0, m.strength(new MemoryKey("SAFE_ENCOUNTER", subject), now));
  }

  public double riskModifier(java.util.UUID id, String action, String target, long now) {
    var m = organisms.get(id);
    return m == null
        ? 0
        : Math.max(
            -.4,
            Math.min(
                .4,
                fearModifier(id, target, now) * .5
                    - m.strength(new MemoryKey(action, target), now) * .18));
  }

  public void place(java.util.UUID id, BiologyExtensions.PlaceKnowledge p) {
    locationRevision.merge(id, 1L, Long::sum);
    var map = knowledge.computeIfAbsent(id, k -> new java.util.LinkedHashMap<>());
    String key = p.profile() + "/" + p.cell();
    map.remove(key);
    map.put(key, p);
    while (map.size() > 32) map.remove(map.keySet().iterator().next());
  }

  public java.util.List<BiologyExtensions.PlaceKnowledge> places(
      java.util.UUID id, String profile, long now) {
    var map = knowledge.get(id);
    return map == null
        ? java.util.List.of()
        : map.values().stream()
            .filter(
                p ->
                    p.profile().equals(profile)
                        && now >= p.when()
                        && now - p.when() <= LearningPolicy.placeMemoryTicks
                        && p.confidence() >= .1)
            .map(
                p ->
                    new BiologyExtensions.PlaceKnowledge(
                        p.profile(),
                        p.cell(),
                        p.x(),
                        p.y(),
                        p.z(),
                        p.score(),
                        p.food(),
                        p.when(),
                        Math.min(
                            1,
                            p.confidence()
                                    * retained(now - p.when(), LearningPolicy.placeMemoryTicks)
                                + .12 * affinity(id, p.cell(), now))))
            .toList();
  }

  private double affinity(java.util.UUID id, long cell, long now) {
    var a = places.get(id);
    return a == null
        ? 0
        : a.entries(now).stream()
            .filter(p -> p.target().encoded().equals("cell:" + cell))
            .mapToDouble(PlaceAffinities.Place::strength)
            .max()
            .orElse(0);
  }

  private static long relative(long time, long source, long receiver) {
    return Math.max(0, receiver - Math.max(0, source - time));
  }

  public void social(
      java.util.UUID first, long firstNow, java.util.UUID second, long secondNow, boolean care) {
    if (first.equals(second)) return;
    String pair =
        first.compareTo(second) < 0
            ? (first + "/" + second) + (care ? "/care" : "/social")
            : (second + "/" + first) + (care ? "/care" : "/social");
    long now = Math.max(firstNow, secondNow);
    var last = exchanges.get(pair);
    if (last != null && now >= last && now - last < 80) return;
    exchanges.remove(pair);
    exchanges.put(pair, now);
    while (exchanges.size() > 256) exchanges.remove(exchanges.keySet().iterator().next());
    var aa = memory(first).entries();
    var bb = memory(second).entries();
    contacted(first, second, firstNow);
    contacted(second, first, secondNow);
    double
        forward =
            (care ? LearningPolicy.careConfidence : LearningPolicy.socialConfidence)
                * trust(second, first, secondNow),
        backward = LearningPolicy.socialConfidence * trust(first, second, firstNow);
    for (var e : aa)
      memory(second)
          .hear(
              new LearnedAssociation(
                  e.key(),
                  e.strength(),
                  relative(e.lastTime(), firstNow, secondNow),
                  e.observations()),
              memory(first).inspectionStrength(e.key(), firstNow) * forward);
    for (var e : bb)
      memory(first)
          .hear(
              new LearnedAssociation(
                  e.key(),
                  e.strength(),
                  relative(e.lastTime(), secondNow, firstNow),
                  e.observations()),
              memory(second).inspectionStrength(e.key(), secondNow) * backward);
    var ca = conducts.computeIfAbsent(first, k -> new ConductLearning());
    var cb = conducts.computeIfAbsent(second, k -> new ConductLearning());
    var ac = ca.conducts();
    var bc = cb.conducts();
    ac.forEach(c -> share(first, second, cb, c, forward, care, firstNow));
    bc.forEach(c -> share(second, first, ca, c, backward, false, secondNow));
    var pa = places.computeIfAbsent(first, k -> new PlaceAffinities());
    var pb = places.computeIfAbsent(second, k -> new PlaceAffinities());
    var ap = pa.entries(firstNow);
    var bp = pb.entries(secondNow);
    ap.forEach(p -> pb.hear(rebase(p, firstNow, secondNow), forward));
    bp.forEach(p -> pa.hear(rebase(p, secondNow, firstNow), backward));
    var ak =
        java.util.List.copyOf(
            knowledge.getOrDefault(first, java.util.Collections.emptyMap()).values());
    var bk =
        java.util.List.copyOf(
            knowledge.getOrDefault(second, java.util.Collections.emptyMap()).values());
    ak.forEach(p -> hearPlace(second, p, firstNow, secondNow, forward));
    bk.forEach(p -> hearPlace(first, p, secondNow, firstNow, backward));
    var acues =
        java.util.List.copyOf(cues.getOrDefault(first, java.util.Collections.emptyMap()).values());
    var bcues =
        java.util.List.copyOf(cues.getOrDefault(second, java.util.Collections.emptyMap()).values());
    acues.forEach(p -> hearCue(second, p, firstNow, secondNow, forward));
    bcues.forEach(p -> hearCue(first, p, secondNow, firstNow, backward));
  }

  private void hearCue(
      java.util.UUID id,
      BiologyExtensions.CuePlace p,
      long source,
      long receiver,
      double discount) {
    if (source < p.when() || source - p.when() > LearningPolicy.placeMemoryTicks) return;
    String key = p.cue() + "/" + p.target();
    var old = cues.getOrDefault(id, java.util.Collections.emptyMap()).get(key);
    double confidence =
        p.confidence() * retained(source - p.when(), LearningPolicy.placeMemoryTicks) * discount;
    if (confidence < .1
        || old != null
            && old.confidence() * retained(receiver - old.when(), LearningPolicy.placeMemoryTicks)
                >= confidence) return;
    cuePlace(
        id,
        new BiologyExtensions.CuePlace(
            p.cue(), p.target(), p.x(), p.y(), p.z(), receiver, confidence));
  }

  private static PlaceAffinities.Place rebase(PlaceAffinities.Place p, long source, long receiver) {
    return new PlaceAffinities.Place(
        p.type(),
        p.target(),
        p.strength(),
        relative(p.lastSuccess(), source, receiver),
        relative(p.lastFailure(), source, receiver),
        relative(p.decayedAt(), source, receiver));
  }

  private void hearPlace(
      java.util.UUID id,
      BiologyExtensions.PlaceKnowledge p,
      long source,
      long receiver,
      double discount) {
    if (source < p.when() || source - p.when() > LearningPolicy.placeMemoryTicks) return;
    var old =
        knowledge
            .getOrDefault(id, java.util.Collections.emptyMap())
            .get(p.profile() + "/" + p.cell());
    double confidence =
        p.confidence() * retained(source - p.when(), LearningPolicy.placeMemoryTicks) * discount;
    if (confidence < .1
        || old != null
            && old.confidence() * retained(receiver - old.when(), LearningPolicy.placeMemoryTicks)
                >= confidence) return;
    long when = relative(p.when(), source, receiver);
    long representedAge = Math.max(0, receiver - when);
    double storedConfidence =
        p.confidence()
            * discount
            * retained(
                Math.max(0, source - p.when() - representedAge), LearningPolicy.placeMemoryTicks);
    place(
        id,
        new BiologyExtensions.PlaceKnowledge(
            p.profile(),
            p.cell(),
            p.x(),
            p.y(),
            p.z(),
            p.score(),
            p.food(),
            when,
            storedConfidence));
  }

  private final UtilityModifierProvider provider =
      (memory, action, target, now) ->
          new PsychologicalModifier(
              (java.util.Set.of(
                              "WALK",
                              "PATROL",
                              "PREEN",
                              "SOCIAL",
                              "PLAY",
                              "EXPLORE",
                              "SHORT_FLIGHT",
                              "CHANGE_PERCH")
                          .contains(action)
                      ? .12
                      : .08)
                  * memory.strength(new MemoryKey(action, target), now),
              "observed action outcome");

  public String id() {
    return "Psychology";
  }

  private ExperienceMemory memory(java.util.UUID id) {
    var existing = organisms.get(id);
    if (existing != null) return existing;
    var memory = new ExperienceMemory(32, elapsed -> Math.pow(.92, Math.max(0, elapsed) / 1200));
    organisms.put(id, memory);
    return memory;
  }

  public void event(java.util.UUID id, BiologyExtensions.Event event) {
    if (event.type().equals("REPRODUCTIVE_SUCCESS")) {
      var c = conducts.computeIfAbsent(id, k -> new ConductLearning());
      c.reproduction(event.subject(), event.time());
      changed(id, c);
    }
    if (event.value() < 0 && conducts.containsKey(id)) {
      var c = conducts.get(id);
      c.failure(event.type(), event.time());
      changed(id, c);
    }
    if (event.type().equals("ENCOUNTER_DANGER"))
      memory(id).forget(new MemoryKey("SAFE_ENCOUNTER", event.subject()));
    memory(id)
        .observe(
            new ExperienceEvent(
                new MemoryKey(event.type(), event.subject()),
                new MemoryStrength(event.value()),
                event.time()),
            event.type().equals("ENCOUNTER_DANGER")
                ? LearningRule.bounded(1)
                : event.type().equals("SAFE_ENCOUNTER") ? LearningRule.bounded(.025) : learning);
    if (event.type().equals("SAFE_ENCOUNTER")) {
      var key = new MemoryKey("ENCOUNTER_DANGER", event.subject());
      if (memory(id).contains(key))
        memory(id)
            .observe(
                new ExperienceEvent(key, new MemoryStrength(0), event.time()),
                LearningRule.bounded(.01));
    }
    if (event.subject().startsWith("block:") || event.subject().startsWith("cell:")) {
      var type =
          event.type().equals("SHELL_SEARCH")
              ? PlaceAffinities.Type.SHELL_RESOURCE
              : java.util.Set.of("NEST", "INCUBATE").contains(event.type())
                  ? PlaceAffinities.Type.NEST_SITE
                  : java.util.Set.of("REST", "CHANGE_PERCH", "ESCAPE").contains(event.type())
                      ? PlaceAffinities.Type.SAFE_PERCH
                      : PlaceAffinities.Type.RESOURCE;
      places
          .computeIfAbsent(id, k -> new PlaceAffinities())
          .update(
              type,
              com.taremon.anchorlib.ai.TargetKey.parse(event.subject()),
              event.value() > 0,
              event.time());
    }
  }

  public double utility(java.util.UUID id, String action, String target, long now) {
    var m = organisms.get(id);
    double legacy = m == null ? 0 : provider.modifier(m, action, target, now).utilityDelta();
    var c = conducts.get(id);
    return c == null || !c.sampled()
        ? legacy
        : Math.min(0, legacy)
            + LearningPolicy.influence * c.value(action)
            + targetBias(id, action, target, now);
  }

  private double targetBias(java.util.UUID id, String action, String target, long now) {
    if (!java.util.Set.of("EXPLORE", "FORAGE", "HABITAT", "IMPROVE_HABITAT").contains(action)
        || !target.startsWith("block:")) return 0;
    try {
      var p = net.minecraft.core.BlockPos.of(Long.parseLong(target.substring(6)));
      return routeBias(id, p.getX() + .5, p.getY(), p.getZ() + .5, now);
    } catch (RuntimeException ignored) {
      return 0;
    }
  }

  public com.google.gson.JsonObject inspect(java.util.UUID id, long now) {
    var out = new com.google.gson.JsonObject();
    var m = organisms.get(id);
    var c = conducts.get(id);
    if ((m == null || m.entries().isEmpty())
        && (c == null || c.conducts().isEmpty())
        && knowledge.getOrDefault(id, java.util.Collections.emptyMap()).isEmpty()
        && cues.getOrDefault(id, java.util.Collections.emptyMap()).isEmpty()
        && !places.containsKey(id)) return out;
    out.addProperty("version", 1);
    var list = new com.google.gson.JsonArray();
    for (var e : m == null ? java.util.List.<LearnedAssociation>of() : m.entries()) {
      var row = new com.google.gson.JsonObject();
      row.addProperty("experience", e.key().type());
      row.addProperty("subject", e.key().subject());
      row.addProperty("strength", m.inspectionStrength(e.key(), now));
      row.addProperty("observations", e.observations());
      row.addProperty("reported", m.reported(e.key()));
      list.add(row);
    }
    out.add("memories", list);
    var learned = new com.google.gson.JsonArray();
    if (c != null)
      for (var v : c.conducts()) {
        var row = new com.google.gson.JsonObject();
        row.addProperty("conduct", String.join(" → ", v.steps()));
        row.addProperty("goal", v.goal());
        row.addProperty("value", c.effective(v, now));
        row.addProperty("benefit", v.rating());
        row.addProperty("confidence", v.confidence());
        row.addProperty("successes", v.evidence());
        row.addProperty("failures", v.failures());
        row.addProperty("reported", v.reported());
        learned.add(row);
      }
    out.add("conducts", learned);
    var locations = new com.google.gson.JsonArray();
    for (var p : knowledge.getOrDefault(id, java.util.Collections.emptyMap()).values()) {
      var row = new com.google.gson.JsonObject();
      row.addProperty("place", "Known " + p.profile() + " habitat");
      row.addProperty("suitability", p.score());
      row.addProperty("food availability", p.food() / (1 + p.food()));
      row.addProperty(
          "confidence", p.confidence() * retained(now - p.when(), LearningPolicy.placeMemoryTicks));
      locations.add(row);
    }
    var affinities = places.get(id);
    if (affinities != null)
      for (var p : affinities.inspectionEntries(now)) {
        var row = new com.google.gson.JsonObject();
        row.addProperty(
            "place", p.type().name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT));
        row.addProperty("strength", p.strength());
        locations.add(row);
      }
    for (var p : cues.getOrDefault(id, java.util.Collections.emptyMap()).values()) {
      var row = new com.google.gson.JsonObject();
      row.addProperty(
          "place", "Observed " + p.cue().toLowerCase(java.util.Locale.ROOT).replace('_', ' '));
      row.addProperty(
          "confidence", p.confidence() * retained(now - p.when(), LearningPolicy.placeMemoryTicks));
      locations.add(row);
    }
    out.add("places", locations);
    return out;
  }

  public boolean inspectorAvailable(java.util.UUID id) {
    var m = organisms.get(id);
    var c = conducts.get(id);
    return m != null && m.size() > 0
        || c != null && !c.conducts().isEmpty()
        || !knowledge.getOrDefault(id, java.util.Collections.emptyMap()).isEmpty()
        || !cues.getOrDefault(id, java.util.Collections.emptyMap()).isEmpty();
  }

  public long inspectorRevision(java.util.UUID id, long now) {
    var m = organisms.get(id);
    var c = conducts.get(id);
    return (m == null ? 0 : m.inspectionRevision()) * 1048576
        + (c == null ? 0 : c.revision()) * 256
        + locationRevision.getOrDefault(id, 0L)
        + now / 1200;
  }

  public com.taremon.anchorlib.inspection.protocol.InspectorProtocol.Document inspectorPage(
      java.util.UUID id, long now, int page) {
    var data = inspect(id, now);
    var items = new java.util.ArrayList<com.google.gson.JsonObject>();
    if (data.has("memories"))
      data.getAsJsonArray("memories").forEach(e -> items.add(e.getAsJsonObject()));
    if (data.has("conducts"))
      data.getAsJsonArray("conducts").forEach(e -> items.add(e.getAsJsonObject()));
    if (data.has("places"))
      data.getAsJsonArray("places").forEach(e -> items.add(e.getAsJsonObject()));
    var rows = com.taremon.anchorlib.inspection.protocol.InspectorPages.of(items, page, 16);
    var array = new com.google.gson.JsonArray();
    rows.rows().forEach(array::add);
    var root = new com.google.gson.JsonObject();
    var body = new com.google.gson.JsonObject();
    body.add("memories", array);
    root.add("Psychology", body);
    return com.taremon.anchorlib.inspection.protocol.InspectorProtocol.document(
        id, "psychology", page, inspectorRevision(id, now), rows.hasNext(), root);
  }

  public net.minecraft.nbt.CompoundTag save(java.util.UUID id) {
    var m = organisms.get(id);
    var t = m == null ? new net.minecraft.nbt.CompoundTag() : m.save();
    if (places.containsKey(id)) t.put("PlaceAffinities", places.get(id).save());
    if (conducts.containsKey(id)) t.put("ConductLearning", conducts.get(id).save());
    var list = new net.minecraft.nbt.ListTag();
    for (var p : knowledge.getOrDefault(id, java.util.Collections.emptyMap()).values()) {
      var row = new net.minecraft.nbt.CompoundTag();
      row.putString("Profile", p.profile());
      row.putLong("Cell", p.cell());
      row.putDouble("X", p.x());
      row.putDouble("Y", p.y());
      row.putDouble("Z", p.z());
      row.putDouble("Score", p.score());
      row.putDouble("Food", p.food());
      row.putLong("When", p.when());
      row.putDouble("Confidence", p.confidence());
      list.add(row);
    }
    if (!list.isEmpty()) t.put("KnownPlaces", list);
    var pending = new net.minecraft.nbt.ListTag();
    for (var n : notices.getOrDefault(id, new java.util.ArrayDeque<>())) {
      var row = new net.minecraft.nbt.CompoundTag();
      row.putString("Type", n.type());
      row.putUUID("Sender", n.sender());
      row.putUUID("Receiver", n.receiver());
      var steps = new net.minecraft.nbt.ListTag();
      n.steps().forEach(s -> steps.add(net.minecraft.nbt.StringTag.valueOf(s)));
      row.put("Steps", steps);
      row.putString("Goal", n.goal());
      row.putDouble("Value", n.value());
      row.putInt("Evidence", n.evidence());
      row.putString("Outcome", n.outcome());
      row.putBoolean("Care", n.care());
      pending.add(row);
    }
    if (!pending.isEmpty()) t.put("PatternNotices", pending);
    var cueTags = new net.minecraft.nbt.ListTag();
    for (var p : cues.getOrDefault(id, java.util.Collections.emptyMap()).values()) {
      var q = new net.minecraft.nbt.CompoundTag();
      q.putString("Cue", p.cue());
      q.putString("Target", p.target());
      q.putDouble("X", p.x());
      q.putDouble("Y", p.y());
      q.putDouble("Z", p.z());
      q.putLong("When", p.when());
      q.putDouble("Confidence", p.confidence());
      cueTags.add(q);
    }
    if (!cueTags.isEmpty()) t.put("CuePlaces", cueTags);
    var contactTags = new net.minecraft.nbt.ListTag();
    contacts
        .getOrDefault(id, java.util.Collections.emptyMap())
        .forEach(
            (peer, when) -> {
              var q = new net.minecraft.nbt.CompoundTag();
              q.putUUID("Peer", peer);
              q.putLong("When", when);
              contactTags.add(q);
            });
    if (!contactTags.isEmpty()) t.put("Contacts", contactTags);
    return t;
  }

  public void load(java.util.UUID id, net.minecraft.nbt.CompoundTag data) {
    memory(id).load(data);
    places.remove(id);
    conducts.remove(id);
    knowledge.remove(id);
    notices.remove(id);
    cues.remove(id);
    contacts.remove(id);
    var cueTags = data.getList("CuePlaces", 10);
    for (int i = 0; i < Math.min(32, cueTags.size()); i++) {
      var q = cueTags.getCompound(i);
      try {
        cuePlace(
            id,
            new BiologyExtensions.CuePlace(
                q.getString("Cue"),
                q.getString("Target"),
                q.getDouble("X"),
                q.getDouble("Y"),
                q.getDouble("Z"),
                q.getLong("When"),
                q.getDouble("Confidence")));
      } catch (IllegalArgumentException ignored) {
      }
    }
    var contactTags = data.getList("Contacts", 10);
    for (int i = 0; i < Math.min(32, contactTags.size()); i++) {
      var q = contactTags.getCompound(i);
      if (q.hasUUID("Peer")) contacted(id, q.getUUID("Peer"), Math.max(0, q.getLong("When")));
    }
    var pending = data.getList("PatternNotices", 10);
    for (int i = Math.max(0, pending.size() - 32); i < pending.size(); i++) {
      var row = pending.getCompound(i);
      if (!row.hasUUID("Sender")
          || !row.hasUUID("Receiver")
          || !java.util.Set.of(
                  "LEARNED_PATTERN",
                  "PATTERN_REINFORCED",
                  "PATTERN_SHARED",
                  "PATTERN_TAUGHT",
                  "PATTERN_WEAKENED")
              .contains(row.getString("Type"))) continue;
      var steps = row.getList("Steps", 8);
      var seq = new java.util.ArrayList<String>();
      for (int j = 0; j < Math.min(ConductLearning.STEP_LIMIT, steps.size()); j++)
        seq.add(steps.getString(j));
      if (!seq.isEmpty())
        notice(
            id,
            new BiologyExtensions.PatternNotice(
                row.getString("Type"),
                row.getUUID("Sender"),
                row.getUUID("Receiver"),
                seq,
                row.getString("Goal"),
                row.getDouble("Value"),
                row.getInt("Evidence"),
                row.getString("Outcome"),
                row.getBoolean("Care")));
    }
    if (data.contains("ConductLearning")) {
      var c = new ConductLearning();
      c.load(data.getCompound("ConductLearning"));
      conducts.put(id, c);
    }
    var list = data.getList("KnownPlaces", 10);
    for (int i = 0; i < Math.min(32, list.size()); i++) {
      var row = list.getCompound(i);
      try {
        place(
            id,
            new BiologyExtensions.PlaceKnowledge(
                row.getString("Profile"),
                row.getLong("Cell"),
                row.getDouble("X"),
                row.getDouble("Y"),
                row.getDouble("Z"),
                row.getDouble("Score"),
                row.getDouble("Food"),
                row.getLong("When"),
                row.getDouble("Confidence")));
      } catch (IllegalArgumentException ignored) {
      }
    }
    if (data.contains("PlaceAffinities")) {
      var affinity = new PlaceAffinities();
      affinity.load(data.getCompound("PlaceAffinities"));
      places.put(id, affinity);
    }
  }

  public void remove(java.util.UUID id) {
    locationRevision.remove(id);
    organisms.remove(id);
    places.remove(id);
    notices.remove(id);
    cues.remove(id);
    contacts.remove(id);
    conducts.remove(id);
    knowledge.remove(id);
    exchanges.keySet().removeIf(k -> k.contains(id.toString()));
  }
}
