package com.taremon.anchorlib.psychology;

@FunctionalInterface
public interface UtilityModifierProvider {
  PsychologicalModifier modifier(ExperienceMemory memory, String action, String target, long now);
}
