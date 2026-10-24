package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Distance-sorted compound skins, preceded by the opaque anatomy of translucent juveniles. */
public final class TranslucentCreaturePass {
  record Draw(
      double distance, int group, int layer, PoseStack pose, MultiBufferSource buffers,
      Consumer<PoseStack> opaque, Consumer<PoseStack> render) {}

  private static final List<Draw> pending = new ArrayList<>();
  private static boolean collecting, flushing, outlineQueued, distanceSorted;
  private static final boolean PROFILE = Boolean.getBoolean("taremon.render.profile");
  private static final org.slf4j.Logger LOGGER =
      org.slf4j.LoggerFactory.getLogger(TranslucentCreaturePass.class);
  private static long frames, totalDraws, totalFlushes, totalNs, drawNs, reefModules, scopedFinishes;
  private static int peakDraws;

  /** Purely diagnostic; never touches the renderer or simulation. */
  static void noteReefModule() {
    if (PROFILE) reefModules++;
  }

  private static void reportFrame() {
    if (!PROFILE || ++frames % 240 != 0) return;
    LOGGER.info("Taremon rendering (last {} frames): transparentDraws={}, endBatches={}, "
        + "transparentPassMs={}, actualDrawingMs={}, reefModules={}, maxPending={}, scopedFinishes={}",
        240, totalDraws, totalFlushes, totalNs / 1_000_000.0,
        drawNs / 1_000_000.0, reefModules, peakDraws, scopedFinishes);
    BiologyRenderProfile.report(LOGGER,240);
    totalDraws = totalFlushes = totalNs = drawNs = reefModules = scopedFinishes = 0;
    peakDraws = 0;
  }

  private TranslucentCreaturePass() {}

  public static boolean defer(
      Entity entity, PoseStack pose, MultiBufferSource buffers, Consumer<PoseStack> draw) {
    return defer(entity, pose, buffers, null, draw);
  }

  public static boolean defer(
      Entity entity, PoseStack pose, MultiBufferSource buffers,
      Consumer<PoseStack> opaque, Consumer<PoseStack> draw) {
    if (!collecting
        || flushing
        || !(buffers instanceof MultiBufferSource.BufferSource
            || buffers instanceof OutlineBufferSource)) return false;
    var copy = snapshot(pose);
    var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    Entity group = entity;
    int layer = 0;
    if (entity instanceof com.taremon.shores.entity.ShellEntity shell
        && shell.sceneManipulator() < 0
        && shell.level().getEntity(shell.ownerId()) instanceof com.taremon.shores.entity.ArticulatedBody owner
        && JuvenileMaterials.translucent(owner.morph(), owner.babyVisual())) {
      group = owner;
      layer = 1; // The enclosing shell must follow its own translucent soft body.
    }
    enqueue(new Draw(group.getBoundingBox().getCenter().distanceToSqr(camera),
        group.getId(), layer, copy, buffers, opaque, draw));
    return true;
  }

  static void enqueue(Draw draw) {
    distanceSorted = false;
    pending.add(draw);
    if (draw.buffers instanceof OutlineBufferSource) outlineQueued = true;
    if (PROFILE) peakDraws = Math.max(peakDraws, pending.size());
  }

  static PoseStack snapshot(PoseStack source) {
    var copy = new PoseStack();
    // mulPose also sets trustedNormals correctly for non-uniform transforms.
    copy.mulPose(source.last().pose());
    copy.last().normal().set(source.last().normal());
    return copy;
  }

  public static void clear() {
    pending.clear();
    collecting = flushing = outlineQueued = false;
    distanceSorted = false;
  }

  private static void finish(MultiBufferSource.BufferSource source) {
    boolean full = CreatureBatchBoundary.finish(source);
    if (PROFILE) { if (full) totalFlushes++; else scopedFinishes++; }
  }

  static void flush(boolean outlinesOnly) {
    if (pending.isEmpty()) return;
    flushing = true;
    long began = PROFILE ? System.nanoTime() : 0;
    try {
      var main = Minecraft.getInstance().renderBuffers().bufferSource();
      finish(main);
      Set<Integer> outlineGroups = null;
      if (outlinesOnly) {
        outlineGroups = new HashSet<>();
        for (var item : pending)
          if (item.buffers instanceof OutlineBufferSource) outlineGroups.add(item.group);
      }
      // Opaque pupils/organs must establish depth before ANY transparent shell writes it.
      for (int i = 0; i < pending.size(); i++) {
        var item = pending.get(i);
        if (item.opaque == null) continue;
        long drawStarted = PROFILE ? System.nanoTime() : 0;
        item.opaque.accept(item.pose);
        if (PROFILE) drawNs += System.nanoTime() - drawStarted;
        if (item.buffers instanceof MultiBufferSource.BufferSource source) finish(source);
        else finish(main);
        // An early outline flush still needs all anatomy first; do not redraw it in the later pass.
        if (outlinesOnly) pending.set(i, new Draw(item.distance, item.group, item.layer,
            item.pose, item.buffers, null, item.render));
      }
      if (!distanceSorted) {
        pending.sort(Comparator.comparingDouble(Draw::distance).reversed()
            .thenComparingInt(Draw::group).thenComparingInt(Draw::layer));
        distanceSorted = true;
      }
      var iterator = pending.iterator();
      while (iterator.hasNext()) {
        var item = iterator.next();
        if (outlinesOnly && !outlineGroups.contains(item.group)) continue;
        long drawStarted = PROFILE ? System.nanoTime() : 0;
        item.render.accept(item.pose);
        if (PROFILE) {
          drawNs += System.nanoTime() - drawStarted;
          totalDraws++;
        }
        if (item.buffers instanceof MultiBufferSource.BufferSource source) finish(source);
        else finish(main);
        iterator.remove();
      }
    } finally {
      if (PROFILE) totalNs += System.nanoTime() - began;
      flushing = false;
    }
  }

  public static void stage(RenderLevelStageEvent event) {
    if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
      clear();
      collecting = true;
    } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
      // Glowing outlines must be submitted before Minecraft composites its outline target.
      if (outlineQueued) {
        flush(true);
        outlineQueued = false;
      }
    } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
      collecting = false;
      try {
        flush(false);
      } finally {
        reportFrame();
        clear();
      }
    }
  }
}
