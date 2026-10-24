package com.taremon.anchorlib.overlay.client;

import com.taremon.anchorlib.overlay.*;
import net.minecraft.client.Minecraft;
import java.util.UUID;
import java.util.function.*;

/** Consumer integration: its item gate, Inspector ownership, anchor label and heartbeat. */
public final class OverlayClientBinding {
  private final ClientOverlayCache cache;
  private final SpatialOverlayRenderer renderer;
  private final Predicate<Minecraft> visible, inspectorOpen;
  private final Supplier<UUID> anchor;
  private final Supplier<String> label;
  private final Runnable heartbeat;
  private final Consumer<OverlaySelection> sender;
  private String dimension;
  private int ticks;

  public OverlayClientBinding(
      OverlayRegistry<?> registry,
      Predicate<Minecraft> visible,
      Predicate<Minecraft> inspectorOpen,
      Supplier<UUID> anchor,
      Supplier<String> label,
      Runnable heartbeat,
      Consumer<OverlaySelection> sender) {
    cache = new ClientOverlayCache(registry);
    renderer = new SpatialOverlayRenderer(cache);
    this.visible = visible;
    this.inspectorOpen = inspectorOpen;
    this.anchor = anchor;
    this.label = label;
    this.heartbeat = heartbeat;
    this.sender = sender;
  }

  public ClientOverlayCache cache() {
    return cache;
  }

  public SpatialOverlayRenderer renderer() {
    return renderer;
  }

  public boolean visible(Minecraft mc) {
    return visible.test(mc);
  }

  public boolean inspectorOpen(Minecraft mc) {
    return inspectorOpen.test(mc);
  }

  public String label() {
    return label.get();
  }

  public void select(String metric, String filter) {
    var next = new OverlaySelection(cache.registry().id(), metric, filter);
    if (cache.select(next)) {
      if (cache.header() == null) renderer.clear();
      sender.accept(next);
    }
  }

  public void reassert() {
    if (cache.selection().active()) sender.accept(cache.selection());
  }

  public void clear() {
    cache.reset();
    renderer.clear();
    ticks = 0;
    dimension = null;
  }

  public void syncContext(Minecraft mc) {
    if (mc.level != null) cache.context(anchor.get(), mc.level.dimension().location().toString());
  }

  public void tick(Minecraft mc) {
    if (mc.level == null || mc.player == null) {
      if (cache.selection().active() || cache.header() != null || dimension != null) clear();
      return;
    }
    String now = mc.level.dimension().location().toString();
    if (dimension != null && !dimension.equals(now)) clear();
    dimension = now;
    syncContext(mc);
    if (cache.selection().active() && ++ticks >= 40) {
      ticks = 0;
      heartbeat.run();
    }
  }
}
