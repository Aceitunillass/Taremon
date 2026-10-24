package com.taremon.anchorlib.biology.inspection;

/** Entity, colony and aggregate adapters expose the same data without a common entity parent. */
public interface BiologicallyInspectable {
  BiologyDiagnostics.State biologyDiagnostics();
}
