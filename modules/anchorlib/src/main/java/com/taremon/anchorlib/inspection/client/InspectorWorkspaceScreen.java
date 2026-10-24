package com.taremon.anchorlib.inspection.client;

import com.google.gson.*;
import com.taremon.anchorlib.inspection.workspace.PlayerObservationText;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;

/** Schema-driven observation workspace. It never evaluates AI or reads ecological cells. */
public class InspectorWorkspaceScreen extends Screen {
  protected final Supplier<JsonObject> snapshot;
  private final Predicate<String> available;
  private final Consumer<String> request;
  private final IntConsumer turn;
  protected final Consumer<JsonObject> send;
  private final boolean individual;

  public interface Preview {
    void update(JsonObject document);

    void render(GuiGraphics graphics, int x, int y, int width, int height, float angle, float zoom);

    boolean ready();
  }

  private Preview preview;
  private float angle = 25, zoom = 1;

  public void preview(Preview preview) {
    this.preview = preview;
  }

  private String section = "overview";
  private boolean editing;
  private boolean details, chartBars, weatherHistory;
  private final InspectorDashboardView dashboardView = new InspectorDashboardView();
  private final List<GuideRichText.Link> helpLinks = new ArrayList<>();
  private final LinkedTooltips helpTips = new LinkedTooltips(k -> GuideAccess.open.accept(k));
  private final BiologyGuidePanel guidePanel = new BiologyGuidePanel();
  private int seriesOffset;
  private boolean debug, normalized = true;
  private int offset, pings;
  private String filter = "All", search = "";
  private long window = 12000;
  private final LinkedHashSet<String> series =
      new LinkedHashSet<>(List.of("Oxygen", "Macroalgae biomass"));
  private int[] staged, original;
  private String genomeIdentity = "", notice = "";

  public InspectorWorkspaceScreen(
      boolean individual,
      Supplier<JsonObject> snapshot,
      Predicate<String> available,
      Consumer<String> request,
      IntConsumer turn,
      Consumer<JsonObject> send) {
    super(Component.literal(individual ? "Individual Inspector" : "Anchor Inspector"));
    this.individual = individual;
    this.snapshot = snapshot;
    this.available = available;
    this.request = request;
    this.turn = turn;
    this.send = send;
    if (!individual && "weather".equals(text(snapshot.get(), "initialSection")))
      section = "weather";
  }

  protected String section() {
    return section;
  }

  protected JsonObject data() {
    var root = snapshot.get();
    return individual && root.has("selected") ? root.getAsJsonObject("selected") : root;
  }

  private static String text(JsonObject o, String k) {
    return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "";
  }

  private static JsonArray array(JsonObject o, String k) {
    return o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : new JsonArray();
  }

  protected void action(String name) {
    var o = new JsonObject();
    o.addProperty("action", name);
    send.accept(o);
  }

  private Button button(int x, int y, int w, String label, Runnable fn) {
    return addRenderableWidget(
        InspectionTheme.button(
            x, y, w, label, fn, () -> label.equals(human(section.replace("debug.", "")))));
  }

  private void choose(String name) {
    helpTips.clear();
    section = name;
    offset = 0;
    request.accept(name);
    rebuildWidgets();
  }

  @Override
  protected void init() {
    boolean searchFocused = getFocused() instanceof EditBox;
    var tabs = new ArrayList<String>();
    for (String s :
        debug
            ? List.of(
                "debug.actions",
                "debug.ai",
                "debug.biology",
                "debug.environment",
                "debug.movement",
                "debug.network",
                "debug.rendering",
                "debug.telemetry",
                "debug.identity")
            : individual
                ? List.of("overview", "mind", "biology", "genome", "history", "relations", "shell")
                : List.of("overview", "individuals", "trends", "history", "weather"))
      if (available.test(s)) tabs.add(s);
    int cols = Math.min(5, Math.max(1, tabs.size())), bw = (width - 16) / cols;
    for (int i = 0; i < tabs.size(); i++) {
      String s = tabs.get(i);
      button(
          8 + i % cols * bw,
          28 + i / cols * 20,
          bw - 2,
          human(s.replace("debug.", "")),
          () -> choose(s));
    }
    button(width - 78, height - 23, 70, "Close", this::onClose);
    if (GuideAccess.available && !debug)
      button(
          individual ? 221 : 82,
          height - 23,
          individual ? Math.min(82, Math.max(24, width - 307)) : 100,
          "Field guide",
          () -> {
            var d = data();
            String key = d.has("guideEntry") ? text(d.getAsJsonObject("guideEntry"), "key") : "";
            GuideAccess.open.accept(key);
          });
    button(
        8,
        height - 23,
        70,
        debug ? "Inspector" : "Debug",
        () -> {
          debug = !debug;
          choose(debug ? "debug.actions" : "overview");
        });
    if (section.equals("overview") && !debug) {
      button(
          width - 106,
          52,
          98,
          details ? "Visual view" : "Details",
          () -> {
            details = !details;
            offset = 0;
            rebuildWidgets();
          });
      if (!individual && !details)
        button(
            width - 210,
            52,
            98,
            chartBars ? "Ring charts" : "Bar charts",
            () -> chartBars = !chartBars);
    }
    if (section.equals("weather") && !debug) {
      int ww = (width - 16) / 4;
      String[] labels = {"Atmosphere", "Tides", "Ecology"};
      String[][] metrics = {
        {"Temperature (°C)", "Rain", "Cloudiness"},
        {"Tide level", "Water level (Y)"},
        {"Oxygen", "Light", "Salinity"}
      };
      for (int i = 0; i < 3; i++) {
        final int category = i;
        button(
            8 + i * ww,
            52,
            ww - 3,
            labels[i],
            () -> {
              series.clear();
              series.addAll(List.of(metrics[category]));
              view();
            });
      }
      button(
          8 + 3 * ww,
          52,
          ww - 3,
          weatherHistory ? "Live conditions" : "History",
          () -> {
            weatherHistory = !weatherHistory;
            offset = 0;
            rebuildWidgets();
          });
      if (weatherHistory) {
        String[] periods = {"1 day", "7 days", "30 days"};
        for (int i = 0; i < 3; i++) {
          final long days = i == 0 ? 1 : i == 1 ? 7 : 30;
          button(
              8 + i * ww,
              76,
              ww - 3,
              periods[i],
              () -> {
                window =
                    days
                        * (data().has("dayLength")
                            ? data().get("dayLength").getAsLong()
                            : com.taremon.anchorlib.time.SimulationCalendar.TICKS_PER_DAY);
                view();
              });
        }
      }
    }
    if (individual) {
      button(82, height - 23, 65, "Anchor", () -> action("back_anchor"));
      button(151, height - 23, 65, "Locate", () -> action("locate"));
    }
    if (section.equals("overview") && !individual) {
      int w = (width - 16) / 5;
      String[] labels = {"Pause", "0.5×", "1×", "2×", "3×"};
      int[] rates = {0, 1, 2, 4, 6};
      for (int i = 0; i < 5; i++) {
        int rate = rates[i];
        button(
                    8 + i * w,
                    height - 67,
                    w - 2,
                    labels[i],
                    () -> {
                      var o = new JsonObject();
                      o.addProperty("action", "simulation_rate");
                      o.addProperty("value", rate);
                      send.accept(o);
                    })
                .active =
            creative();
      }
    }
    if (section.equals("individuals")) {
      int w = (width - 24) / 3;
      int i = 0;
      for (String group : List.of("All", "Animals", "Colonies")) {
        button(
            8 + i++ * (w + 4),
            72,
            w,
            group,
            () -> {
              filter = group;
              view();
            });
      }
      var box = new EditBox(font, 8, 94, width - 16, 18, Component.literal("Search"));
      box.setValue(search);
      box.setMaxLength(64);
      box.setResponder(
          v -> {
            search = v;
            view();
          });
      addRenderableWidget(box);
      if (searchFocused) setFocused(box);
    }
    if (section.equals("trends")) {
      int w = (width - 16) / 7;
      String[] labels = {
        "6 hours", "1 day", "3 days", "7 days", "30 days", "All", normalized ? "Normalized" : "Raw"
      };
      long[] values = {3000, 12000, 36000, 84000, 360000, 0};
      for (int i = 0; i < 7; i++) {
        int n = i;
        button(
            8 + i * w,
            72,
            w - 2,
            labels[i],
            () -> {
              if (n < 6) {
                window = values[n];
                view();
              } else {
                normalized = !normalized;
                rebuildWidgets();
              }
            });
      }
      int seen = 0, i = 0;
      for (var e : array(data(), "availableSeries")) {
        if (seen++ < seriesOffset) continue;
        if (i >= 6) break;
        String s = e.getAsString();
        int n = i++;
        button(
            8 + n % 3 * ((width - 16) / 3),
            94 + n / 3 * 20,
            (width - 20) / 3,
            (series.contains(s) ? "✓ " : "+ ") + s,
            () -> {
              if (series.contains(s)) series.remove(s);
              else if (series.size() < 6) series.add(s);
              view();
              rebuildWidgets();
            });
      }
    }
    if (section.equals("trends")) {
      button(
          8,
          height - 45,
          75,
          "Series <",
          () -> {
            seriesOffset = Math.max(0, seriesOffset - 6);
            rebuildWidgets();
          });
      button(
          87,
          height - 45,
          75,
          "Series >",
          () -> {
            seriesOffset =
                Math.min(
                    Math.max(0, array(data(), "availableSeries").size() - 1), seriesOffset + 6);
            rebuildWidgets();
          });
    }
    if (section.equals("genome") && data().has("genomeChoices")) {
      loadGenome();
      if (!editing) button(83, 72, 65, "Copy", () -> genomeAction(2));
      if (creative() && !editing) {
        button(
            8,
            72,
            65,
            "Edit",
            () -> {
              editing = true;
              rebuildWidgets();
            });
      }
      if (creative() && editing) {
        String[] labels = {"Apply", "Cancel", "Copy", "Paste", "Randomize", "Reset"};
        int w = (width - 16) / 6;
        for (int i = 0; i < 6; i++) {
          int n = i;
          button(8 + i * w, 72, w - 2, labels[i], () -> genomeAction(n));
        }
      }
      int y = 112;
      int locusRow = 0;
      for (var e : array(data(), "genomeChoices")) {
        if (locusRow++ < offset) continue;
        var locus = e.getAsJsonObject();
        int n = locus.get("index").getAsInt();
        if (y >= height - 44) break;
        var choices = locus.getAsJsonArray("choices");
        String label = alleleLabel(choices, staged[n]);
        button(
            8,
            y,
            width - 16,
            text(locus, "label") + "   " + label + (staged[n] != original[n] ? " *" : ""),
            () -> {
              if (!creative() || !editing) return;
              minecraft.setScreen(new AlleleSelector(this, n, choices));
            });
        y += 19;
      }
    }
    if (section.equals("debug.actions")) {
      int i = 0;
      for (var e : array(data(), "actions")) {
        var a = e.getAsJsonObject();
        if (text(a, "id").equals("apply_genome") || text(a, "id").equals("phenotype")) continue;
        int n = i++;
        button(
            8 + n % 2 * ((width - 16) / 2),
            74 + n / 2 * 21,
            (width - 20) / 2,
            text(a, "label"),
            () -> {
              var args = new JsonObject();
              if (text(a, "id").equals("phenotype")) args.addProperty("value", 0);
              execute(
                  text(a, "id"),
                  args,
                  a.has("confirmation") && a.get("confirmation").getAsBoolean());
            });
      }
    }
    if (section.equals("individuals") || section.equals("relations")) {
      int y = section.equals("individuals") ? 119 : 75;
      int cardIndex = 0;
      for (var e : array(data(), "cards")) {
        if (cardIndex++ < offset) continue;
        var card = e.getAsJsonObject();
        if (y >= height - 47) break;
        String id = text(card, "uuid");
        button(
            8,
            y,
            width - 16,
            text(card, "role")
                + (card.has("role") ? " · " : "")
                + text(card, "name")
                + (card.has("loaded") && !card.get("loaded").getAsBoolean() ? " · Unloaded" : ""),
            () -> {
              var o = new JsonObject();
              o.addProperty(
                  "action",
                  card.has("loaded") && !card.get("loaded").getAsBoolean()
                      ? "locate"
                      : "open_related");
              o.addProperty("selected", id);
              send.accept(o);
            });
        y += 20;
      }
    }
    if (section.equals("debug.actions")
        && creative()
        && array(data(), "actions").asList().stream()
            .anyMatch(e -> text(e.getAsJsonObject(), "id").equals("phenotype"))) {
      for (int n = 0; n < 4; n++) {
        int v = n;
        button(
            8 + n * 65,
            height - 46,
            60,
            "Body " + (char) ('A' + n),
            () -> {
              var params = new JsonObject();
              params.addProperty("value", v);
              execute("phenotype", params, false);
            });
      }
    }
    if (section.equals("shell")) {
      button(8, 72, 65, "Rotate", () -> angle += 30);
      button(77, 72, 65, "Zoom +", () -> zoom = Math.min(3, zoom + .2f));
      button(146, 72, 65, "Zoom −", () -> zoom = Math.max(.3f, zoom - .2f));
      button(
          215,
          72,
          65,
          "Reset",
          () -> {
            angle = 25;
            zoom = 1;
          });
    }
    if (section.equals("history")
        || section.equals("individuals")
        || section.equals("debug.actions") && !individual) {
      button(
          width - 160,
          height - 45,
          70,
          "Previous",
          () -> {
            turn.accept(-1);
            offset = 0;
          });
      button(
          width - 86,
          height - 45,
          78,
          "Next",
          () -> {
            turn.accept(1);
            offset = 0;
          });
    }
  }

  private boolean creative() {
    var s = snapshot.get();
    return s.has("creative") && s.get("creative").getAsBoolean();
  }

  private static String human(String s) {
    if (s.isEmpty()) return s;
    return Character.toUpperCase(s.charAt(0)) + s.substring(1).replace('_', ' ');
  }

  private void view() {
    offset = 0;
    var o = new JsonObject();
    o.addProperty("action", "view");
    o.addProperty("filter", filter);
    o.addProperty("search", search);
    o.addProperty("window", window);
    var a = new JsonArray();
    series.forEach(a::add);
    o.add("series", a);
    send.accept(o);
    request.accept(section);
    turn.accept(-999);
  }

  private void execute(String id, JsonObject args, boolean confirmation) {
    if (!creative()) {
      notice = "Creative mode required";
      return;
    }
    Runnable apply =
        () -> {
          var o = new JsonObject();
          o.addProperty("action", "debug_execute");
          o.addProperty("debugAction", id);
          o.add("parameters", args);
          o.addProperty("confirmed", confirmation);
          send.accept(o);
        };
    if (confirmation)
      minecraft.setScreen(
          new ConfirmScreen(
              ok -> {
                minecraft.setScreen(this);
                if (ok) apply.run();
              },
              Component.literal("Confirm intervention"),
              Component.literal(human(id))) {
            private int heartbeat;

            @Override
            public void tick() {
              super.tick();
              if (++heartbeat % 40 == 0) InspectorWorkspaceScreen.this.action("ping");
            }
          });
    else apply.run();
  }

  private void loadGenome() {
    String identity = text(data(), "uuid");
    var a = data().getAsJsonObject("genomeCompact").getAsJsonArray("alleles");
    if (staged == null || !identity.equals(genomeIdentity)) {
      genomeIdentity = identity;
      original = new int[17];
      for (int i = 0; i < 17; i++) original[i] = a.get(i).getAsInt();
      staged = original.clone();
    } else {
      int[] latest = new int[17];
      for (int i = 0; i < 17; i++) latest[i] = a.get(i).getAsInt();
      if (!Arrays.equals(original, latest)) {
        boolean clean = Arrays.equals(staged, original) || Arrays.equals(staged, latest);
        original = latest;
        if (clean) {
          staged = latest.clone();
          editing = false;
        }
      }
    }
  }

  private static String alleleLabel(JsonArray choices, int value) {
    for (var e : choices) {
      var c = e.getAsJsonObject();
      if (c.get("value").getAsInt() == value) return text(c, "label");
    }
    return "Invalid allele";
  }

  private boolean validate(int[] values) {
    if (values.length != 17) return false;
    for (var e : array(data(), "genomeChoices")) {
      var row = e.getAsJsonObject();
      int i = row.get("index").getAsInt();
      boolean found = false;
      for (var c : row.getAsJsonArray("choices"))
        if (c.getAsJsonObject().get("value").getAsInt() == values[i]) found = true;
      if (!found) return false;
    }
    return true;
  }

  private void genomeAction(int operation) {
    if (staged == null) return;
    switch (operation) {
      case 0 -> {
        var p = new JsonObject();
        var a = new JsonArray();
        for (int v : staged) a.add(v);
        p.add("alleles", a);
        execute("apply_genome", p, true);
      }
      case 1 -> {
        staged = original.clone();
        editing = false;
      }
      case 5 -> staged = original.clone();
      case 2 -> {
        var a = new JsonArray();
        for (int v : staged) a.add(v);
        minecraft.keyboardHandler.setClipboard(a.toString());
      }
      case 3 -> {
        try {
          var a = JsonParser.parseString(minecraft.keyboardHandler.getClipboard()).getAsJsonArray();
          int[] v = new int[a.size()];
          for (int i = 0; i < v.length; i++) {
            double n = a.get(i).getAsDouble();
            if (n != Math.rint(n)) throw new IllegalArgumentException();
            v[i] = (int) n;
          }
          if (!validate(v)) throw new IllegalArgumentException();
          staged = v;
          notice = "Pasted to draft";
        } catch (RuntimeException e) {
          notice = "Invalid Genome-17 clipboard";
        }
      }
      case 4 -> {
        var random = new Random();
        for (var e : array(data(), "genomeChoices")) {
          var row = e.getAsJsonObject();
          var choices = row.getAsJsonArray("choices");
          staged[row.get("index").getAsInt()] =
              choices.get(random.nextInt(choices.size())).getAsJsonObject().get("value").getAsInt();
        }
      }
    }
    rebuildWidgets();
  }

  @Override
  public void tick() {
    request.accept(section);
    if (section.equals("genome") && data().has("genomeCompact")) loadGenome();
    if (preview != null && section.equals("shell")) preview.update(data());
    if (++pings >= 40) {
      pings = 0;
      action("ping");
    }
    String revision =
        (snapshot.get().has("sections")
                ? snapshot.get().getAsJsonObject("sections").keySet().hashCode()
                : 0)
            + text(data(), "workspaceSection")
            + array(data(), "cards").hashCode()
            + array(data(), "actions").hashCode()
            + array(data(), "availableSeries").hashCode()
            + data().has("genomeChoices");
    if (!revision.equals(widgetRevision)) {
      widgetRevision = revision;
      rebuildWidgets();
    }
  }

  private String widgetRevision = "";

  @Override
  public void renderBackground(GuiGraphics g, int x, int y, float p) {}

  @Override
  public void render(GuiGraphics g, int mx, int my, float p) {
    g.fillGradient(0, 0, width, height, 0xff0d222b, 0xff18383d);
    g.fill(0, 0, width, 24, 0xff0c1c24);
    g.fill(8, 23, width - 8, 24, 0xff816f50);
    helpLinks.clear();
    var d = data();
    g.drawString(
        font,
        (debug ? "Debug | " : individual ? "Inspector | " : "Anchor | ")
            + (individual ? text(d, "name") : "Entire Anchor"),
        8,
        10,
        0xfff2dcad,
        false);
    int top = 76;
    if (d.has("sectionUnavailable") && d.get("sectionUnavailable").getAsBoolean()) {
      g.drawString(
          font, "This page is unavailable. Retrying…", 10, 83, InspectionTheme.MUTED, false);
      super.render(g, mx, my, p);
      return;
    }
    if (!section.equals("overview") && !section.equals(text(d, "workspaceSection"))) {
      g.drawString(
          font,
          "Loading observations…",
          8,
          section.equals("individuals") ? 126 : top,
          0xffb2c9c6,
          false);
      super.render(g, mx, my, p);
      return;
    }
    if (section.equals("weather") && !debug) {
      if (weatherHistory) {
        g.drawString(
            font,
            "Observed history · each curve uses its displayed range",
            10,
            103,
            0xffb6d4cb,
            false);
        trends(g, d);
      } else dashboardView.render(g, font, d, width, height, offset, mx, my, false, true);
    } else if (section.equals("overview") && !debug && !details) {
      if (!individual)
        g.drawString(font, "ECOSYSTEM / local observatory", 10, 56, 0xffa9c8c2, false);
      dashboardView.render(g, font, d, width, height, offset, mx, my, chartBars, individual);
    } else if (section.equals("shell")) {
      if (preview != null && preview.ready())
        preview.render(g, 8, 98, width - 16, height - 146, angle, zoom);
      else
        g.drawString(font, "Shell preview unavailable while unloaded", 8, 100, 0xffb2c9c6, false);
    } else if (section.equals("mind") && d.has("mind")) playerMind(g, d.getAsJsonObject("mind"));
    else if (section.equals("trends")) trends(g, d);
    else if (section.equals("biology") && !debug && d.has("guideSummary"))
      guidePanel.render(g, font, d, width, height, offset);
    else if (!Set.of("individuals", "relations", "genome", "debug.actions").contains(section)) {
      var lines = new ArrayList<String>();
      if (section.equals("history")) {
        for (var e : array(d, "historyRows")) {
          var row = e.getAsJsonObject();
          String type = row.has("kind") ? text(row, "kind") : text(row, "event");
          lines.add(text(row, "date") + " · " + PlayerObservationText.eventTitle(type));
          lines.add(PlayerObservationText.eventDetail(type, text(row, "detail")));
          lines.add("");
        }
        if (lines.isEmpty()) lines.add("No significant events recorded");
      } else if (d.has("fields")) {
        for (var e : d.getAsJsonObject("fields").entrySet()) {
          var v = e.getValue();
          String value =
              com.taremon.anchorlib.inspection.workspace.InspectorFieldFormat.value(e.getKey(), v);
          lines.add(e.getKey() + ": " + value);
        }
      }
      if (debug)
        for (var e : d.entrySet())
          if (!Set.of("fields", "uuid", "name", "morph", "workspaceSection").contains(e.getKey()))
            lines.add(e.getKey() + ": " + e.getValue());
      g.enableScissor(
          8, top, width - 8, height - (section.equals("overview") && !individual ? 73 : 48));
      int y = top;
      for (int i = offset;
          i < lines.size() && y < height - (section.equals("overview") && !individual ? 73 : 48);
          i++)
        for (var line : font.split(Component.literal(lines.get(i)), width - 20)) {
          g.drawString(font, line, 10, y, 0xffdbe8e5, false);
          y += 12;
        }
      g.disableScissor();
    }
    g.drawString(
        font,
        notice.isEmpty() ? text(snapshot.get(), "inspectorError") : notice,
        8,
        height - 36,
        0xffffc783,
        false);
    super.render(g, mx, my, p);
    if (section.equals("biology") && !debug && d.has("guideSummary"))
      guidePanel.tooltips(g, mx, my, width, height);
    if (!debug && section.equals("genome") && d.has("genomeChoices") && staged != null) {
      if (GuideAccess.available && d.has("genomeIntroduction"))
        helpParagraph(g, text(d, "genomeIntroduction"), 95);
      int row = 0, y = 112;
      for (var value : array(d, "genomeChoices")) {
        if (row++ < offset) continue;
        var locus = value.getAsJsonObject();
        int n = locus.get("index").getAsInt();
        if (y >= height - 44) break;
        String label = text(locus, "label");
        String full =
            label
                + "   "
                + alleleLabel(locus.getAsJsonArray("choices"), staged[n])
                + (staged[n] != original[n] ? " *" : "");
        int x = Math.max(12, (width - font.width(full)) / 2);
        int size = Math.min(font.width(label), width - x - 12);
        g.fill(x, y + 14, x + size, y + 15, 0xff7fbaa9);
        helpLinks.add(new GuideRichText.Link(x, y + 5, size, 11, "term:gene_" + n, label));
        y += 19;
      }
    }
    if (!debug) helpTips.render(g, helpLinks, mx, my, width, height);
  }

  private int helpParagraph(GuiGraphics g, String text, int y) {
    return GuideRichText.draw(
            g, font, text, 12, y, width - 24, InspectionTheme.TEXT, helpLinks, 76, height - 48)
        + 6;
  }

  private record MindBranch(int x, int y, int width, String key) {
    boolean contains(double px, double py) {
      return px >= x && px < x + width && py >= y && py < y + 18;
    }
  }

  private final java.util.Set<String> foldedMind = new java.util.HashSet<>();
  private final java.util.List<MindBranch> mindBranches = new java.util.ArrayList<>();
  private int mindMaximumOffset;

  private int mindText(GuiGraphics g, String value, int y, int depth) {
    int x = 16 + depth * 12;
    int end =
        GuideRichText.draw(
                g,
                font,
                value,
                x,
                y,
                Math.max(40, width - x - 16),
                InspectionTheme.TEXT,
                helpLinks,
                76,
                height - 48)
            + 7;
    if (depth > 0 && end > 76 && y < height - 48)
      g.fill(x - 7, Math.max(y, 76), x - 6, Math.min(end, height - 48), 0xff3c6268);
    return end;
  }

  private boolean mindBranch(
      GuiGraphics g, String key, String label, int y, int depth, boolean openByDefault) {
    boolean open = openByDefault ? !foldedMind.contains(key) : foldedMind.contains(key);
    int x = 12 + depth * 12;
    if (y >= 76 && y + 18 <= height - 48) {
      g.fill(x, y, width - 12, y + 18, 0xff243e47);
      g.drawString(
          font,
          font.plainSubstrByWidth((open ? "− " : "+ ") + label, width - x - 20),
          x + 4,
          y + 5,
          0xffbce0d4,
          false);
      mindBranches.add(new MindBranch(x, y, width - 12 - x, key));
    }
    return open;
  }

  private void playerMind(GuiGraphics g, JsonObject mind) {
    mindBranches.clear();
    g.enableScissor(8, 76, width - 8, height - 48);
    int start = 78 - offset * 14, y = start;
    y =
        mindText(
            g,
            "[[utility|Intention]]: " + PlayerObservationText.clean(text(mind, "selected")),
            y,
            0);
    if (mindBranch(g, "influences", "What matters → choosing a goal", y, 0, true)) {
      y += 23;
      if (mind.has("influences"))
        for (var entry : mind.getAsJsonObject("influences").entrySet()) {
          if (!entry.getValue().isJsonPrimitive()) continue;
          String key =
              switch (entry.getKey()) {
                case "Habitat" -> "suitability";
                case "Threat" -> "fear";
                case "Experience" -> "memory";
                default -> entry.getKey().toLowerCase(Locale.ROOT).replace(' ', '_');
              };
          var v = entry.getValue().getAsJsonPrimitive();
          String value =
              v.isNumber()
                  ? Math.round(Math.max(0, Math.min(1, v.getAsDouble())) * 100) + "%"
                  : PlayerObservationText.clean(v.getAsString());
          y = mindText(g, "[[" + key + "|" + entry.getKey() + "]] · " + value, y, 1);
        }
    } else y += 23;
    if (mindBranch(g, "options", "Choices → selected intention", y, 0, true)) {
      y += 23;
      int n = 0;
      for (var raw : array(mind, "options")) {
        var choice = raw.getAsJsonObject();
        boolean chosen = choice.has("selected") && choice.get("selected").getAsBoolean();
        boolean available = choice.has("available") && choice.get("available").getAsBoolean();
        String label = PlayerObservationText.clean(text(choice, "label"));
        // Stable action labels keep expansion attached to the option when score order changes.
        if (mindBranch(
            g,
            "option:" + text(choice, "label"),
            label + (chosen ? " · Chosen" : available ? " · Possible" : " · Unavailable"),
            y,
            1,
            false)) {
          y += 23;
          y =
              mindText(
                  g,
                  "[[utility|Priority]] · "
                      + Math.round(
                          Math.max(
                                  0,
                                  Math.min(
                                      1,
                                      choice.has("score") ? choice.get("score").getAsDouble() : 0))
                              * 100)
                      + "%",
                  y,
                  2);
          String need = PlayerObservationText.clean(text(choice, "need"));
          if (!need.isBlank()) y = mindText(g, "Serves: " + need, y, 2);
          if (choice.has("experience")
              && choice.get("experience").isJsonPrimitive()
              && choice.get("experience").getAsJsonPrimitive().isNumber()) {
            double bias = choice.get("experience").getAsDouble();
            y =
                mindText(
                    g,
                    "[[memory|Past experience]]: "
                        + (bias > 0
                            ? "encourages this choice"
                            : bias < 0 ? "discourages this choice" : "no learned preference"),
                    y,
                    2);
          }
          y =
              mindText(
                  g,
                  chosen
                      ? "Selected for execution; the outcome is still evaluated."
                      : available
                          ? "Considered alongside the other available choices."
                          : "Cannot be performed in the present conditions.",
                  y,
                  2);
        } else y += 23;
        n++;
      }
      if (n == 0) y = mindText(g, "No recent decision has been observed yet.", y, 1);
    } else y += 23;
    if (mindBranch(g, "execution", "Intention → action → outcome", y, 0, true)) {
      y += 23;
      y = mindText(g, "Doing now: " + PlayerObservationText.clean(text(mind, "execution")), y, 1);
      y =
          mindText(
              g,
              "[[perception|Attention]]: " + PlayerObservationText.clean(text(mind, "target")),
              y,
              2);
      y =
          mindText(
              g,
              "[[memory|Experience]] records the result. Choosing an action does not mean it"
                  + " succeeded.",
              y,
              2);
    } else y += 23;
    if (mind.has("lastOutcome")) {
      var outcome = mind.getAsJsonObject("lastOutcome");
      y = mindText(g, "Last observed result: " + PlayerObservationText.clean(text(outcome,"action")), y, 1);
      y = mindText(g, PlayerObservationText.clean(text(outcome,"result")), y, 2);
    }
    mindMaximumOffset = Math.max(0, (y - start - (height - 126) + 13) / 14);
    g.disableScissor();
  }

  private void node(GuiGraphics g, int x, int y, int w, String label, int color) {
    g.fill(x, y, x + w, y + 20, color);
    g.drawString(font, font.plainSubstrByWidth(label, w - 8), x + 4, y + 7, 0xffe7eeed, false);
  }

  private void mind(GuiGraphics g, JsonObject m, int mx, int my) {
    int w = (width - 40) / 3,
        x1 = 8,
        x2 = 16 + w,
        x3 = 24 + 2 * w,
        y = 77 - offset * 20,
        spacing = Math.max(20, Math.min(28, (height - 120) / 6));
    Component tooltip = null;
    g.enableScissor(8, 76, width - 8, height - 48);
    int i = 0;
    if (m.has("influences"))
      for (var e : m.getAsJsonObject("influences").entrySet()) {
        node(
            g,
            x1,
            y + i * spacing,
            w,
            e.getKey()
                + " "
                + (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()
                    ? String.format(Locale.ROOT, "%.2f", e.getValue().getAsDouble())
                    : e.getValue().getAsString()),
            0xff304957);
        g.fill(x1 + w, y + i * spacing + 11, x2, y + i * spacing + 12, 0xff546c75);
        i++;
      }
    i = 0;
    for (var e : array(m, "options")) {
      var option = e.getAsJsonObject();
      node(
          g,
          x2,
          y + i * spacing,
          w,
          String.format(Locale.ROOT, "%.2f", option.get("score").getAsDouble())
              + "  "
              + text(option, "label"),
          option.get("selected").getAsBoolean()
              ? 0xff376e58
              : option.get("available").getAsBoolean() ? 0xff35444a : 0xff242f34);
      if (mx >= x2
          && mx < x2 + w
          && my >= Math.max(76, y + i * spacing)
          && my < Math.min(height - 48, y + i * spacing + 20))
        tooltip =
            Component.literal(
                text(option, "label")
                    + (option.has("experience")
                        ? String.format(
                            Locale.ROOT,
                            " · Biology %.2f · Experience %+.2f",
                            option.get("biology").getAsDouble(),
                            option.get("experience").getAsDouble())
                        : ""));
      if (option.get("selected").getAsBoolean())
        g.fill(x2 + w, y + i * spacing + 11, x3, y + i * spacing + 12, 0xff7cbc91);
      i++;
    }
    node(g, x3, y, w, text(m, "selected"), 0xff376e58);
    node(g, x3, y + 42, w, text(m, "execution"), 0xff304957);
    g.drawString(
        font, font.plainSubstrByWidth(text(m, "target"), w), x3, y + 73, 0xffb2c9c6, false);
    if (m.has("learning")) {
      var learning = m.getAsJsonObject("learning");
      int ly =
          y
              + Math.max(8, m.has("influences") ? m.getAsJsonObject("influences").size() + 1 : 8)
                  * spacing;
      g.drawString(
          font,
          "Individual learning — physiology and instinct remain authoritative",
          x1,
          ly,
          0xffb8ded0,
          false);
      ly += 22;
      for (var entry : learning.entrySet()) {
        if (!entry.getValue().isJsonPrimitive()) continue;
        String value =
            entry.getValue().getAsJsonPrimitive().isNumber()
                ? String.format(Locale.ROOT, "%.2f", entry.getValue().getAsDouble())
                : entry.getValue().getAsString();
        g.drawString(
            font,
            font.plainSubstrByWidth(entry.getKey() + ": " + value, width - 30),
            x1,
            ly,
            0xffbfd0d3,
            false);
        ly += 18;
      }
      for (var item : array(learning, "Learned preferences")) {
        var row = item.getAsJsonObject();
        String label =
            text(row, "Context")
                + " / "
                + text(row, "Action")
                + " / "
                + text(row, "Scope")
                + String.format(
                    Locale.ROOT,
                    " · Preference %.2f · Confidence %.2f · Evidence %d",
                    row.get("Preference").getAsDouble(),
                    row.get("Confidence").getAsDouble(),
                    row.get("Evidence").getAsInt());
        g.drawString(font, font.plainSubstrByWidth(label, width - 30), x1, ly, 0xffa8c9b8, false);
        ly += 18;
      }
      for (var item : array(learning, "Recent experiences")) {
        var row = item.getAsJsonObject();
        String label =
            text(row, "Action")
                + " / "
                + text(row, "Context")
                + String.format(
                    Locale.ROOT,
                    " · Reward %+.2f · Change %+.3f · Age %d ticks",
                    row.get("Reward (signed)").getAsDouble(),
                    row.get("Preference change (signed)").getAsDouble(),
                    row.get("Age (simulation ticks)").getAsLong());
        g.drawString(font, font.plainSubstrByWidth(label, width - 30), x1, ly, 0xffb7c2de, false);
        ly += 18;
      }
    }
    g.disableScissor();
    g.drawString(font, "Influences", x1, 65, 0xff9bb6bd, false);
    g.drawString(font, "Options", x2, 65, 0xff9bb6bd, false);
    g.drawString(font, "Selected / execution", x3, 65, 0xff9bb6bd, false);
    if (tooltip != null) g.renderTooltip(font, tooltip, mx, my);
  }

  private void trends(GuiGraphics g, JsonObject d) {
    var a = array(d, "series");
    long firstTick = Long.MAX_VALUE, lastTick = 0;
    for (var item : a)
      for (var point : array(item.getAsJsonObject(), "points")) {
        long t = point.getAsJsonObject().get("tick").getAsLong();
        firstTick = Math.min(firstTick, t);
        lastTick = Math.max(lastTick, t);
      }
    boolean recorded = false;
    for (var row : a) if (array(row.getAsJsonObject(), "points").size() >= 2) recorded = true;
    if (!recorded) {
      g.drawString(
          font,
          "Collecting observations… history starts when measurements exist.",
          10,
          124,
          0xffa9c6bd,
          false);
      return;
    }
    int controls = 40;
    int top = 100 + controls, bottom = height - 49;
    if (top + 30 >= bottom) return;
    int[] colors = {0xff80cce3, 0xff80d597, 0xfff3d277, 0xffd5a9df, 0xffe59d82, 0xffbfcbd0};
    int n = 0;
    for (var e : a) {
      var s = e.getAsJsonObject();
      var points = array(s, "points");
      if (points.size() < 2) continue;
      double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
      for (var pt : points) {
        double v = pt.getAsJsonObject().get("value").getAsDouble();
        min = Math.min(min, v);
        max = Math.max(max, v);
      }
      int y0 = normalized ? top : top + n * (bottom - top) / Math.max(1, a.size()),
          y1 = normalized ? bottom : y0 + (bottom - top) / Math.max(1, a.size()) - 14;
      g.drawString(
          font,
          text(s, "name") + " [" + String.format(Locale.ROOT, "%.2f–%.2f", min, max) + "]",
          12,
          y0 + n * (normalized ? 10 : 0),
          colors[n % 6],
          false);
      int px = 10, py = y1;
      for (int i = 0; i < points.size(); i++) {
        double v = points.get(i).getAsJsonObject().get("value").getAsDouble();
        double ratio = max == min ? .5 : (v - min) / (max - min);
        int
            x =
                10
                    + (int)
                        ((double)
                                (points.get(i).getAsJsonObject().get("tick").getAsLong()
                                    - firstTick)
                            * (width - 20)
                            / Math.max(1, lastTick - firstTick)),
            y = y1 - (int) (ratio * Math.max(1, y1 - y0 - 12));
        if (i > 0) {
          int steps = Math.max(Math.abs(x - px), Math.abs(y - py));
          for (int k = 0; k <= steps; k++) {
            int xx = px + (x - px) * k / Math.max(1, steps),
                yy = py + (y - py) * k / Math.max(1, steps);
            g.fill(xx, yy, xx + 1, yy + 1, colors[n % 6]);
          }
        }
        px = x;
        py = y;
      }
      n++;
    }
    if (!a.isEmpty()) {
      var points = array(a.get(0).getAsJsonObject(), "points");
      if (!points.isEmpty()) {
        g.drawString(
            font,
            com.taremon.anchorlib.time.SimulationCalendar.format(
                points.get(0).getAsJsonObject().get("tick").getAsLong(),
                d.has("dayLength")
                    ? d.get("dayLength").getAsLong()
                    : com.taremon.anchorlib.time.SimulationCalendar.TICKS_PER_DAY),
            10,
            bottom + 3,
            0xff9bb6bd,
            false);
        String end =
            com.taremon.anchorlib.time.SimulationCalendar.format(
                points.get(points.size() - 1).getAsJsonObject().get("tick").getAsLong(),
                d.has("dayLength")
                    ? d.get("dayLength").getAsLong()
                    : com.taremon.anchorlib.time.SimulationCalendar.TICKS_PER_DAY);
        g.drawString(font, end, width - 10 - font.width(end), bottom + 3, 0xff9bb6bd, false);
      }
    }
  }

  @Override
  public boolean mouseClicked(double x, double y, int button) {
    if (button == 0 && !debug && helpTips.click(x, y)) return true;
    if (button == 0 && !debug && section.equals("mind"))
      for (var branch : mindBranches)
        if (branch.contains(x, y)) {
          if (!foldedMind.add(branch.key())) foldedMind.remove(branch.key());
          return true;
        }
    if (button == 0 && !debug)
      for (var link : helpLinks)
        if (link.contains(x, y)) {
          GuideAccess.open.accept(link.key());
          return true;
        }
    if (button == 0
        && section.equals("biology")
        && !debug
        && data().has("guideSummary")
        && guidePanel.click(x, y)) return true;
    if (button == 0
        && section.equals("overview")
        && !individual
        && !debug
        && !details
        && y >= 76
        && y < height - 73) {
      String key = dashboardView.click(x, y);
      if (!key.isEmpty()) {
        filter = key;
        search = "";
        section = "individuals";
        offset = 0;
        view();
        rebuildWidgets();
        return true;
      }
    }
    return super.mouseClicked(x, y, button);
  }

  @Override
  public boolean mouseScrolled(double x, double y, double dx, double dy) {
    helpTips.clear();
    guidePanel.clear();
    if (section.equals("mind") && !debug) {
      offset = Math.max(0, Math.min(mindMaximumOffset, offset + (dy < 0 ? 2 : -2)));
      return true;
    }
    if (section.equals("biology") && !debug && data().has("guideSummary")) {
      offset = Math.max(0, Math.min(guidePanel.maximumOffset(), offset + (dy < 0 ? 2 : -2)));
      return true;
    }
    if ((section.equals("overview") && !debug && !details)
        || (section.equals("weather") && !weatherHistory)) {
      offset =
          Math.max(
              0,
              Math.min(
                  dashboardView.maximumOffset(
                      height, individual || section.equals("weather") ? 48 : 73),
                  offset + (dy < 0 ? 2 : -2)));
      return true;
    }
    offset =
        Math.max(0, Math.min(section.equals("genome") ? 16 : 10000, offset + (dy < 0 ? 2 : -2)));
    if (Set.of("genome", "individuals", "relations").contains(section)) rebuildWidgets();
    return true;
  }

  @Override
  public boolean keyPressed(int key, int scan, int mods) {
    if (key == 256 && section.equals("biology") && guidePanel.pop()) return true;
    return super.keyPressed(key, scan, mods);
  }

  private final class AlleleSelector extends Screen {
    private final InspectorWorkspaceScreen parent;
    private final int locus;
    private final JsonArray choices;
    private int heartbeat;

    @Override
    public void tick() {
      if (++heartbeat % 40 == 0) parent.action("ping");
    }

    AlleleSelector(InspectorWorkspaceScreen parent, int locus, JsonArray choices) {
      super(Component.literal("Locus " + String.format(Locale.ROOT, "%02d", locus + 1)));
      this.parent = parent;
      this.locus = locus;
      this.choices = choices;
    }

    @Override
    protected void init() {
      int columns = Math.min(6, choices.size()), w = Math.min(110, (width - 24) / columns);
      for (int i = 0; i < choices.size(); i++) {
        var value = choices.get(i).getAsJsonObject();
        addRenderableWidget(
            com.taremon.anchorlib.inspection.client.InspectionTheme.builder(
                    Component.literal(text(value, "label")),
                    b -> {
                      staged[locus] = value.get("value").getAsInt();
                      minecraft.setScreen(parent);
                    })
                .bounds(12 + i % columns * w, 50 + i / columns * 25, w - 3, 22)
                .build());
      }
      addRenderableWidget(
          com.taremon.anchorlib.inspection.client.InspectionTheme.builder(
                  Component.literal("Cancel"), b -> onClose())
              .bounds(12, height - 30, 80, 20)
              .build());
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float p) {
      g.fill(0, 0, width, height, 0xff192931);
      g.drawString(font, title, 12, 20, 0xfff2dcad, false);
      super.render(g, x, y, p);
    }

    @Override
    public void renderBackground(GuiGraphics g, int x, int y, float p) {}

    @Override
    public void onClose() {
      minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
      return false;
    }
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void onClose() {
    action(individual ? "close" : "inspector_closed");
    super.onClose();
  }
}
