package com.taremon.anchorlib.inspection;

import java.util.*;
import com.google.gson.JsonObject;

/** Generic consumer-defined panels; no dependency on biological state. */
public interface InspectorExtension<T> {
  String id();

  Optional<JsonObject> snapshot(T subject);
}
