package com.taremon.shores.network;

import com.taremon.anchorlib.overlay.ScalarBuffer;
import com.taremon.anchorlib.environment.MarineCellGrid;

/** Legacy source compatibility, implemented by AnchorLib's shape-independent buffer. */
public final class QuantizedVolume {
  public static final int COUNT = MarineCellGrid.cellCount(),
      MASK_BYTES = (COUNT + 7) / 8,
      FULL_BYTES = COUNT + MASK_BYTES;
  private final ScalarBuffer data;

  public QuantizedVolume() {
    this(COUNT);
  }

  public QuantizedVolume(int count) {
    data = new ScalarBuffer(count);
  }

  public int count() {
    return data.count();
  }

  private QuantizedVolume(ScalarBuffer data) {
    this.data = data;
  }

  public boolean available(int i) {
    return data.available(i);
  }

  public int value(int i) {
    return data.value(i);
  }

  public void set(int i, boolean available, double value) {
    data.set(i, available, value);
  }

  public byte[] full() {
    return data.full();
  }

  public static QuantizedVolume full(byte[] data) {
    return full(COUNT, data);
  }

  public static QuantizedVolume full(int count, byte[] data) {
    return new QuantizedVolume(ScalarBuffer.full(count, data));
  }

  public byte[] delta(QuantizedVolume before) {
    return data.delta(before.data);
  }

  public static QuantizedVolume apply(QuantizedVolume before, byte[] data) {
    if (before == null) throw new IllegalArgumentException();
    return new QuantizedVolume(ScalarBuffer.apply(before.data, data));
  }
}
