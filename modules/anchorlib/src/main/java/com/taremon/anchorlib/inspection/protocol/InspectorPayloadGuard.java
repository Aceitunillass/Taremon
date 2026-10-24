package com.taremon.anchorlib.inspection.protocol;

import java.util.*;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Generic preflight guard; diagnostics cannot tear down a player's connection. */
public final class InspectorPayloadGuard {
  private static final Logger LOG = LoggerFactory.getLogger(InspectorPayloadGuard.class);
  private static final Map<String, Long> warnings = new LinkedHashMap<>();

  public static void send(
      InspectorProtocol.Document document, long now, Consumer<InspectorProtocol.Document> sender) {
    int original;
    try {
      original = InspectorProtocol.bytes(document);
    } catch (RuntimeException e) {
      original = InspectorProtocol.EMERGENCY + 1;
    }
    var safe = InspectorProtocol.prepare(document);
    int bytes = InspectorProtocol.bytes(safe);
    LOG.debug(
        "Inspector target={} section={} page={} bytes={}",
        safe.target(),
        safe.section(),
        safe.page(),
        bytes);
    if (original >= (safe.base() ? 24 * 1024 : InspectorProtocol.SECTION_WARN)) {
      String key = safe.target() + ":" + safe.section();
      Long last = warnings.get(key);
      if (last == null || now - last >= 200) {
        LOG.warn(
            "Inspector bounded response target={} section={} originalBytes={} sentBytes={} status={}",
            safe.target(),
            safe.section(),
            original,
            bytes,
            safe.error());
        warnings.put(key, now);
        while (warnings.size() > 256) warnings.remove(warnings.keySet().iterator().next());
      }
    }
    InspectorProtocol.guardedSend(safe, sender);
  }

  private InspectorPayloadGuard() {}
}
