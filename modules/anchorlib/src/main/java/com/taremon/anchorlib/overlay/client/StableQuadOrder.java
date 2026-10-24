package com.taremon.anchorlib.overlay.client;

import com.mojang.blaze3d.vertex.VertexSorting;
import org.joml.Vector3f;
import it.unimi.dsi.fastutil.ints.*;

/** Exact far-to-near ordering. Reuses arrays; uploads only when ordering actually changes. */
public final class StableQuadOrder implements VertexSorting, IntComparator {
  private Vector3f[] points;
  private int[] order = new int[0];
  private float[] distances = new float[0];
  private float x = Float.NaN, y, z;
  public long sorts, checks;
  private boolean initialized;

  public boolean camera(float X, float Y, float Z) {
    if (initialized && X == x && Y == y && Z == z) return false;
    x = X;
    y = Y;
    z = Z;
    if (points == null) return false;
    checks++;
    for (int i = 0; i < points.length; i++) distances[i] = points[i].distanceSquared(x, y, z);
    boolean valid = initialized;
    for (int i = 1; i < order.length && valid; i++)
      valid = distances[order[i - 1]] >= distances[order[i]];
    initialized = true;
    if (valid) return false;
    IntArrays.quickSort(order, this);
    sorts++;
    return true;
  }

  public int[] sort(Vector3f[] points) {
    if (this.points != points) {
      this.points = points;
      order = new int[points.length];
      distances = new float[points.length];
      for (int i = 0; i < order.length; i++) order[i] = i;
      initialized = false;
      float X = Float.isNaN(x) ? 0 : x, Y = y, Z = z;
      x = Float.NaN;
      camera(X, Y, Z);
    }
    return order;
  }

  public int compare(int a, int b) {
    return Float.compare(distances[b], distances[a]);
  }

  public void clear() {
    points = null;
    order = new int[0];
    distances = new float[0];
    initialized = false;
    x = Float.NaN;
  }
}
