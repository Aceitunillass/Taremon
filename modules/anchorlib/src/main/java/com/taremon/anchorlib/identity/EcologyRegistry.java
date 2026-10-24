package com.taremon.anchorlib.identity;

import java.util.*;

/** Register during setup, then freeze. Lookups are O(1), never reflective. */
public final class EcologyRegistry {
  private final Map<String, Guild> guilds = new LinkedHashMap<>();
  private final Map<String, Morph> morphs = new LinkedHashMap<>();
  private final Map<Guild, List<Morph>> forms = new HashMap<>();
  private boolean frozen;

  public static void validateId(String id) {
    if (id == null || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
      throw new IllegalArgumentException("Invalid ecological ID: " + id);
  }

  private void mutable() {
    if (frozen) throw new IllegalStateException("Registry is frozen");
  }

  public Guild registerGuild(String id) {
    mutable();
    Guild g = new Guild(id);
    if (guilds.putIfAbsent(id, g) != null)
      throw new IllegalArgumentException("Duplicate Guild " + id);
    forms.put(g, new ArrayList<>());
    return g;
  }

  public <T extends Morph> T registerMorph(T morph) {
    mutable();
    validateId(morph.id());
    if (guilds.get(morph.guild().id()) != morph.guild())
      throw new IllegalArgumentException("Unregistered Guild");
    if (morphs.putIfAbsent(morph.id(), morph) != null)
      throw new IllegalArgumentException("Duplicate Morph");
    forms.get(morph.guild()).add(morph);
    return morph;
  }

  public Guild guild(String id) {
    return guilds.get(id);
  }

  public Morph morph(String id) {
    return morphs.get(id);
  }

  public Collection<Guild> guilds() {
    return Collections.unmodifiableCollection(guilds.values());
  }

  public List<Morph> morphs(Guild g) {
    return Collections.unmodifiableList(forms.getOrDefault(g, List.of()));
  }

  public void freeze() {
    frozen = true;
  }
}
