package com.taremon.anchorlib.overlay;

import java.util.*;

/** Bounded, atomic reassembly; incomplete snapshots never replace the retained view. */
public final class OverlayFragments {
  public static final int CHUNK = 32768,
      MAX_TOTAL = 5000000,
      MAX_PARTS = (MAX_TOTAL + CHUNK - 1) / CHUNK;

  public record Part(UUID id, int total, int index, int length, byte[] bytes) {
    public Part {
      if (id == null
          || total < 1
          || total > MAX_PARTS
          || index < 0
          || index >= total
          || length < 1
          || length > MAX_TOTAL
          || total != (length + CHUNK - 1) / CHUNK
          || bytes == null
          || bytes.length != Math.min(CHUNK, length - index * CHUNK))
        throw new IllegalArgumentException("Invalid overlay fragment");
      bytes = bytes.clone();
    }
  }

  public static List<Part> split(byte[] data, UUID id) {
    if (data.length < 1 || data.length > MAX_TOTAL) throw new IllegalArgumentException();
    var out = new ArrayList<Part>();
    int n = (data.length + CHUNK - 1) / CHUNK;
    for (int i = 0; i < n; i++)
      out.add(
          new Part(
              id,
              n,
              i,
              data.length,
              Arrays.copyOfRange(data, i * CHUNK, Math.min(data.length, (i + 1) * CHUNK))));
    return List.copyOf(out);
  }

  public static final class Receiver {
    private record Pending(byte[] bytes, BitSet present, int total, long at) {}

    private final Map<UUID, Pending> pending = new LinkedHashMap<>();

    public byte[] accept(Part part, long now) {
      pending.entrySet().removeIf(e -> now - e.getValue().at() > 30000);
      var p = pending.get(part.id());
      if (p == null) {
        if (pending.size() >= 4) pending.remove(pending.keySet().iterator().next());
        p = new Pending(new byte[part.length()], new BitSet(part.total()), part.total(), now);
        pending.put(part.id(), p);
      }
      if (p.bytes().length != part.length() || p.total() != part.total()) {
        pending.remove(part.id());
        throw new IllegalArgumentException("Conflicting overlay fragments");
      }
      if (!p.present().get(part.index())) {
        System.arraycopy(part.bytes(), 0, p.bytes(), part.index() * CHUNK, part.bytes().length);
        p.present().set(part.index());
      }
      if (p.present().cardinality() != p.total()) return null;
      pending.remove(part.id());
      return p.bytes();
    }

    public int pending() {
      return pending.size();
    }

    public void clear() {
      pending.clear();
    }
  }

  private OverlayFragments() {}
}
