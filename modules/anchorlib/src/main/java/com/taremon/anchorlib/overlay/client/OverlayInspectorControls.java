package com.taremon.anchorlib.overlay.client;

import com.taremon.anchorlib.overlay.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.Button;

/** Registry-generated controls, embedded in a consumer's existing Inspector. */
public final class OverlayInspectorControls {
  private final OverlayClientBinding binding;
  private String expanded;
  private boolean advanced;

  public OverlayInspectorControls(OverlayClientBinding binding) {
    this.binding = binding;
    var selected = binding.cache().registry().metric(binding.cache().selection().metric());
    if (selected instanceof CategoricalMetric<?>) expanded = selected.id();
  }

  private void button(Consumer<Button> add, int x, int y, int w, String text, Runnable action) {
    add.accept(
        com.taremon.anchorlib.inspection.client.InspectionTheme.button(x, y, w, text, action));
  }

  public int add(Consumer<Button> add, int x, int y, int width, Runnable refresh) {
    int w = (width - 4) / 3, index = 0;
    var cache = binding.cache();
    for (var metric : cache.registry().metrics())
      if (metric instanceof ScalarMetric<?> || metric instanceof VectorMetric<?>) {
        int i = index++;
        button(
            add,
            x + (i % 3) * (w + 2),
            y + (i / 3) * 20,
            w,
            OverlayUi.text(metric.label())
                + (cache.selection().metric().equals(metric.id()) ? " ON" : ""),
            () -> {
              binding.select(
                  cache.selection().metric().equals(metric.id()) ? "off" : metric.id(), "");
              refresh.run();
            });
      }
    int row = y + ((index + 2) / 3) * 20;
    for (var metric : cache.registry().metrics())
      if (metric instanceof CategoricalMetric<?> c) {
        String id = metric.id();
        button(
            add,
            x,
            row,
            width,
            OverlayUi.text(metric.label())
                + (id.equals(cache.selection().metric())
                    ? " — " + OverlayUi.text(c.category(cache.selection().filter()).label())
                    : "")
                + (id.equals(expanded) ? " ▾" : " ▸"),
            () -> {
              expanded = id.equals(expanded) ? null : id;
              refresh.run();
            });
        row += 20;
        if (id.equals(expanded)) {
          int i = 0;
          for (var category : c.categories()) {
            int n = i++;
            button(
                add,
                x + n % 3 * (w + 2),
                row + n / 3 * 20,
                w,
                OverlayUi.text(category.label())
                    + (id.equals(cache.selection().metric())
                            && category.id().equals(cache.selection().filter())
                        ? " ON"
                        : ""),
                () -> {
                  boolean selected =
                      id.equals(cache.selection().metric())
                          && category.id().equals(cache.selection().filter());
                  binding.select(selected ? "off" : id, selected ? "" : category.id());
                  refresh.run();
                });
          }
          row += ((i + 2) / 3) * 20;
        }
      }
    var view = OverlayClientOptions.view();
    button(
        add,
        x,
        row,
        width,
        "Visual range: " + view.rangeLabel() + " (simulation unchanged)",
        () -> {});
    row += 20;
    int rw = (width - 8) / 5;
    int[] ranges = {16, 24, 32, 48, 0};
    for (int i = 0; i < ranges.length; i++) {
      int radius = ranges[i];
      button(
          add,
          x + i * (rw + 2),
          row,
          rw,
          (radius == 0 ? "Full" : Integer.toString(radius)) + (view.radius() == radius ? " ✓" : ""),
          () -> {
            OverlayClientOptions.set(OverlayClientOptions.view().withRadius(radius));
            refresh.run();
          });
    }
    row += 20;
    int half = (width - 2) / 2;
    button(
        add,
        x,
        row,
        half,
        view.boundaries() ? "Boundaries + nearby" : "All cell faces",
        () -> {
          var v = OverlayClientOptions.view();
          OverlayClientOptions.set(
              new OverlayView(v.radius(), !v.boundaries(), v.xray(), v.arrowLod()));
          refresh.run();
        });
    button(
        add,
        x + half + 2,
        row,
        half,
        view.xray() ? "X-ray" : "Depth occlusion",
        () -> {
          var v = OverlayClientOptions.view();
          OverlayClientOptions.set(
              new OverlayView(v.radius(), v.boundaries(), !v.xray(), v.arrowLod()));
          refresh.run();
        });
    row += 20;
    button(add,x,row,width,advanced?"Advanced diagnostics ▾":"Advanced diagnostics ▸",()->{advanced=!advanced;refresh.run();});
    row+=20;if(!advanced)return row+10;
    button(
        add,
        x,
        row,
        half,
        OverlayClientOptions.showStats ? "Render stats ON" : "Render stats OFF",
        () -> {
          OverlayClientOptions.stats();
          refresh.run();
        });
    button(
        add,
        x + half + 2,
        row,
        half,
        binding.renderer().stats.recording() ? "Stop profile" : "Profile 30 seconds",
        () -> {
          binding.renderer().stats.toggle();
          refresh.run();
        });
    return row + 30;
  }
}
