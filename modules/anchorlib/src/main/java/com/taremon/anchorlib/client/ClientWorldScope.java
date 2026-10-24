package com.taremon.anchorlib.client;

/** Identity boundary for derived client state. No Minecraft client dependency. */
public final class ClientWorldScope {
  private Object world;

  public boolean changed(Object next) {
    if (world == next) return false;
    world = next;
    return true;
  }
}
