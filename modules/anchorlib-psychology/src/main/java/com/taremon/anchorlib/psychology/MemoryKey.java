package com.taremon.anchorlib.psychology;

public record MemoryKey(String type, String subject) {
  public MemoryKey {
    java.util.Objects.requireNonNull(type);
    subject = subject == null ? "" : subject;
  }
}
