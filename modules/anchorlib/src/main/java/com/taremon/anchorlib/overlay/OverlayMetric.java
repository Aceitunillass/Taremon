package com.taremon.anchorlib.overlay;

public sealed interface OverlayMetric<C> permits ScalarMetric, CategoricalMetric, VectorMetric {
  enum Family {
    CELL_SCALAR,
    BLOCK_CATEGORICAL,
    CELL_VECTOR
  }

  String id();

  OverlayText label();

  Family family();
}
