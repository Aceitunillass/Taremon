package com.taremon.anchorlib.psychology;

public record LearnedAssociation(
    MemoryKey key, MemoryStrength strength, long lastTime, int observations) {}
