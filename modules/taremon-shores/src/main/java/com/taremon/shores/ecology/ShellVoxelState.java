package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** Material history indexed by the shell's existing canonical 1/16 voxel order. */
public final class ShellVoxelState {
  private final BitSet removed = new BitSet(), living = new BitSet();

  public boolean present(int index, int constructed) {
    return index >= 0 && index < constructed && !removed.get(index);
  }

  public boolean living(int index, int constructed) {
    return present(index, constructed) && living.get(index);
  }

  public boolean remove(int index, int constructed) {
    if (!present(index, constructed)) return false;
    removed.set(index);
    living.clear(index);
    return true;
  }

  public boolean replace(int index, int constructed) {
    if (!present(index, constructed) || living.get(index)) return false;
    living.set(index);
    return true;
  }

  public int mineral(int constructed) {
    return constructed
        - removed.get(0, constructed).cardinality()
        - living.get(0, constructed).cardinality();
  }

  public int presentCount(int constructed) {
    return constructed - removed.get(0, constructed).cardinality();
  }

  public int tissue(int constructed) {
    return living.get(0, constructed).cardinality();
  }

  public void killTissue(int constructed) {
    removed.or(living.get(0, constructed));
    living.clear();
  }

  public boolean damaged() {
    return !removed.isEmpty();
  }

  public String synchronizedMask() {
    return Base64.getEncoder().encodeToString(removed.toByteArray())
        + ":"
        + Base64.getEncoder().encodeToString(living.toByteArray());
  }

  public void synchronizedMask(String encoded, int limit) {
    String[] fields = encoded.split(":", -1);
    if (fields.length != 2) throw new IllegalArgumentException();
    var a = BitSet.valueOf(Base64.getDecoder().decode(fields[0]));
    var b = BitSet.valueOf(Base64.getDecoder().decode(fields[1]));
    if (a.length() > limit || b.length() > limit)
      throw new IllegalArgumentException("Shell mask exceeds geometry");
    b.andNot(a);
    removed.clear();
    removed.or(a);
    living.clear();
    living.or(b);
  }

  public void save(CompoundTag tag) {
    tag.putLongArray("RemovedVoxels", removed.toLongArray());
    tag.putLongArray("LivingVoxels", living.toLongArray());
  }

  public void load(CompoundTag tag, int total) {
    var a = BitSet.valueOf(tag.getLongArray("RemovedVoxels"));
    var b = BitSet.valueOf(tag.getLongArray("LivingVoxels"));
    if (a.length() > total || b.length() > total)
      throw new IllegalArgumentException("Saved shell mask exceeds geometry");
    b.andNot(a);
    removed.clear();
    removed.or(a);
    living.clear();
    living.or(b);
  }
}
