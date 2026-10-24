package com.taremon.anchorlib.inspection.protocol;

import java.util.*;

public interface InspectorSectionProvider<T> {
  Set<String> sections(T subject);

  long revision(T subject, String section, long now);

  InspectorProtocol.Document section(T subject, String section, int page, long now);
}
