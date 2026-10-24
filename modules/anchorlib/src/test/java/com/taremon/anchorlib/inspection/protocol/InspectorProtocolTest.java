package com.taremon.anchorlib.inspection.protocol;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import com.taremon.anchorlib.ai.TargetKey;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

class InspectorProtocolTest {
  final UUID id = UUID.fromString("00000000-0000-0000-0000-000000000123");

  InspectorProtocol.Document doc(String section, InspectorProtocol.Fields fields) {
    return new InspectorProtocol.Document(id, section, 0, 7, false, false, "", fields, Map.of());
  }

  InspectorProtocol.Document roundTrip(InspectorProtocol.Document d) {
    var b = new FriendlyByteBuf(Unpooled.buffer());
    try {
      InspectorProtocol.CODEC.encode(b, d);
      assertTrue(b.readableBytes() <= InspectorProtocol.EMERGENCY);
      return InspectorProtocol.CODEC.decode(b);
    } finally {
      b.release();
    }
  }

  @Test
  void changingViewInvalidatesPagesAndPendingOnlyForItsTarget() {
    var cache = new InspectorSectionCache();
    var a = java.util.UUID.randomUUID();
    var b = java.util.UUID.randomUUID();
    var fields = new com.google.gson.JsonObject();
    fields.addProperty("total", 12);
    cache.accept(InspectorProtocol.document(a, "individuals", 0, 9, true, fields));
    cache.accept(InspectorProtocol.document(a, "individuals", 1, 9, false, fields));
    cache.accept(InspectorProtocol.document(b, "overview", 0, 9, false, fields));
    assertTrue(cache.request(a, "individuals", 0, -2, 100, 20));
    cache.invalidate(a);
    assertNull(cache.get(a, "individuals", 0));
    assertNull(cache.get(a, "individuals", 1));
    assertNotNull(cache.get(b, "overview", 0));
    assertTrue(cache.request(a, "individuals", 0, -2, 101, 20));
    assertEquals(-1, cache.known(a, "individuals", 0));
  }

  @Test
  void baseContainsOnlySummaryAndRevisionIds() {
    var data = new JsonObject();
    data.addProperty("name", "Mussel #3");
    data.addProperty("hunger", .2);
    var d = InspectorProtocol.document(id, "base", 0, 1, false, data);
    assertTrue(InspectorProtocol.bytes(d) < InspectorProtocol.BASE_TARGET);
    assertEquals(d, roundTrip(d));
    assertFalse(d.ui().has("genome"));
  }

  @Test
  void reproducesLegacyOverflowAndRejectsSafely() {
    String legacy = "x".repeat(322839);
    var b = new FriendlyByteBuf(Unpooled.buffer());
    try {
      assertThrows(RuntimeException.class, () -> b.writeUtf(legacy, 262144));
    } finally {
      b.release();
    }
    var rows = new ArrayList<InspectorProtocol.Value>();
    for (int i = 0; i < 32; i++) {
      var fields = new LinkedHashMap<String, InspectorProtocol.Value>();
      for (int j = 0; j < 24; j++)
        fields.put("trace" + j, new InspectorProtocol.Text("x".repeat(1024)));
      rows.add(new InspectorProtocol.Fields(fields));
    }
    var d =
        doc(
            "utility",
            new InspectorProtocol.Fields(Map.of("candidates", new InspectorProtocol.Items(rows))));
    assertTrue(InspectorProtocol.bytes(d) > 262144);
    var received = roundTrip(d);
    assertEquals("SECTION_TOO_LARGE", received.error());
    assertTrue(InspectorProtocol.bytes(received) < 256);
  }

  @Test
  void sectionHardBudgetUsesBytesNotCharacters() {
    var m = new LinkedHashMap<String, InspectorProtocol.Value>();
    for (int i = 0; i < 30; i++) m.put("row" + i, new InspectorProtocol.Text("界".repeat(1024)));
    var d = doc("utility", new InspectorProtocol.Fields(m));
    assertTrue(InspectorProtocol.bytes(d) > InspectorProtocol.SECTION_HARD);
    assertEquals("SECTION_TOO_LARGE", roundTrip(d).error());
  }

  @Test
  void baseOverBudgetShortensSafely() {
    var m = new LinkedHashMap<String, InspectorProtocol.Value>();
    for (int i = 0; i < 40; i++) m.put("label" + i, new InspectorProtocol.Text("x".repeat(1024)));
    var d = roundTrip(doc("base", new InspectorProtocol.Fields(m)));
    assertTrue(InspectorProtocol.bytes(d) <= InspectorProtocol.BASE_HARD);
    assertEquals("BASE_TRUNCATED", d.error());
  }

  @Test
  void unicodeSurrogatesNeverCrashEncoding() {
    String text = "é界🙂".repeat(300) + "\ud800X\udc00";
    var d =
        roundTrip(
            doc(
                "history",
                new InspectorProtocol.Fields(Map.of("text", new InspectorProtocol.Text(text)))));
    assertTrue(((InspectorProtocol.Text) d.data().values().get("text")).value().length() <= 1024);
  }

  @Test
  void tagsRoundTripWithoutDiagnosticStrings() {
    for (TargetKey k :
        List.of(
            new TargetKey.NoTarget(),
            new TargetKey.EntityTarget(id),
            new TargetKey.BlockTarget(123456L),
            new TargetKey.CellTarget(654321L),
            new TargetKey.SemanticTarget("food"))) {
      var d =
          doc(
              "utility",
              new InspectorProtocol.Fields(Map.of("target", new InspectorProtocol.Target(k))));
      assertEquals(d, roundTrip(d));
    }
  }

  @Test
  void semanticTargetIsBounded() {
    var d =
        doc(
            "utility",
            new InspectorProtocol.Fields(
                Map.of(
                    "target",
                    new InspectorProtocol.Target(new TargetKey.SemanticTarget("x".repeat(5000))))));
    var t = (InspectorProtocol.Target) roundTrip(d).data().values().get("target");
    assertTrue(((TargetKey.SemanticTarget) t.value()).id().length() <= 128);
  }

  @Test
  void requestUsesTypedUuidRevisionAndPage() {
    var q = new InspectorProtocol.SectionRequest(id, "genome", 123, 2);
    var b = new FriendlyByteBuf(Unpooled.buffer());
    try {
      InspectorProtocol.REQUEST_CODEC.encode(b, q);
      assertTrue(b.readableBytes() < 64);
      assertEquals(q, InspectorProtocol.REQUEST_CODEC.decode(b));
    } finally {
      b.release();
    }
  }

  @Test
  void utilityNextPageHasRemainingCandidates() {
    var all = java.util.stream.IntStream.range(0, 24).boxed().toList();
    var first = InspectorPages.of(all, 0, 16);
    var second = InspectorPages.of(all, 1, 16);
    assertEquals(16, first.rows().size());
    assertEquals(8, second.rows().size());
    assertTrue(first.hasNext());
    assertFalse(second.hasNext());
    assertEquals(
        all,
        java.util.stream.Stream.concat(first.rows().stream(), second.rows().stream()).toList());
  }

  @Test
  void iteratorOnlyReadsRequestedSemanticPage() {
    var calls = new AtomicInteger();
    var iterator =
        java.util.stream.IntStream.range(0, 10000)
            .mapToObj(
                i -> {
                  calls.incrementAndGet();
                  return i;
                })
            .iterator();
    var p = InspectorPages.of(iterator, 0, 16);
    assertEquals(16, p.rows().size());
    assertTrue(calls.get() <= 17);
    assertTrue(p.hasNext());
  }

  @Test
  void allRequiredCollectionBudgetsArePageSizes() {
    for (int max : List.of(16, 32)) {
      var p = InspectorPages.of(java.util.stream.IntStream.range(0, 80).boxed().toList(), 1, max);
      assertEquals(max, p.rows().size());
      assertTrue(p.hasNext());
    }
  }

  @Test
  void unchangedStaticRevisionSuppressesResend() {
    var cache = new InspectorSectionCache();
    var d = doc("genome", new InspectorProtocol.Fields(Map.of()));
    cache.accept(d);
    assertFalse(cache.request(id, "genome", 0, 7, 100, 20));
    assertTrue(cache.request(id, "genome", 0, 8, 100, 20));
  }

  @Test
  void unchangedReplyRetainsCachedData() {
    var cache = new InspectorSectionCache();
    var d =
        doc(
            "genome",
            new InspectorProtocol.Fields(Map.of("value", new InspectorProtocol.IntValue(17))));
    cache.accept(d);
    cache.accept(
        new InspectorProtocol.Document(
            id, "genome", 0, 7, false, true, "", new InspectorProtocol.Fields(Map.of()), Map.of()));
    assertEquals(d, cache.get(id, "genome", 0));
  }

  @Test
  void duplicatePendingRequestsCoalesce() {
    var cache = new InspectorSectionCache();
    assertTrue(cache.request(id, "utility", 0, 7, 100, 10));
    assertFalse(cache.request(id, "utility", 0, 7, 101, 10));
    cache.accept(doc("utility", new InspectorProtocol.Fields(Map.of())));
    assertFalse(cache.request(id, "utility", 0, 8, 102, 10));
    assertTrue(cache.request(id, "utility", 0, 8, 110, 10));
  }

  @Test
  void unloadedTargetReturnsSmallTypedError() {
    var safe =
        roundTrip(
            InspectorProtocol.error(
                doc("movement", new InspectorProtocol.Fields(Map.of())), "INVALID_TARGET"));
    assertEquals("INVALID_TARGET", safe.error());
    assertTrue(InspectorProtocol.bytes(safe) < 128);
  }

  @Test
  void localAndRemoteUseSameBoundedCodec() {
    var data =
        new InspectorProtocol.Fields(Map.of("speed", new InspectorProtocol.NumberValue(.03)));
    assertEquals(roundTrip(doc("movement", data)), roundTrip(doc("movement", data)));
  }

  @Test
  void thirtyTwoRelativeRoutePointsUseThreeFloatsEach() {
    var points = new ArrayList<InspectorProtocol.Value>();
    for (int i = 0; i < 32; i++) points.add(new InspectorProtocol.Vector(i * .1f, 2, -i * .2f));
    var d =
        roundTrip(
            doc(
                "movement",
                new InspectorProtocol.Fields(
                    Map.of("routePoints", new InspectorProtocol.Items(points)))));
    assertEquals(
        32, ((InspectorProtocol.Items) d.data().values().get("routePoints")).values().size());
    assertTrue(InspectorProtocol.bytes(d) < 1024);
  }

  @Test
  void guardCallsSenderExactlyOnceWithSafeError() {
    var count = new AtomicInteger();
    var d =
        doc(
            "history",
            new InspectorProtocol.Fields(
                Map.of(
                    "rows",
                    new InspectorProtocol.Items(
                        Collections.nCopies(100, new InspectorProtocol.Text("x"))))));
    InspectorPayloadGuard.send(
        d,
        100,
        safe -> {
          count.incrementAndGet();
          assertEquals("SECTION_TOO_LARGE", safe.error());
          assertTrue(InspectorProtocol.bytes(safe) < 256);
        });
    assertEquals(1, count.get());
  }
}
