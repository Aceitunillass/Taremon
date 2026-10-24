package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;

import com.taremon.shores.ecology.ShellVoxelState;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShellOcclusion077Test {
  static final float[] PLANE = {0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 1, 0};
  static final Class<?> QUAD =
      Arrays.stream(ShellRenderer.class.getDeclaredClasses())
          .filter(c -> c.getSimpleName().equals("Quad"))
          .findFirst()
          .orElseThrow();
  static final Class<?> FRAGMENT =
      Arrays.stream(ShellRenderer.class.getDeclaredClasses())
          .filter(c -> c.getSimpleName().equals("Fragment"))
          .findFirst()
          .orElseThrow();

  static Object record(Class<?> type, Object... args) throws Exception {
    var constructor =
        Arrays.stream(type.getDeclaredConstructors())
            .filter(c -> c.getParameterCount() == args.length)
            .findFirst()
            .orElseThrow();
    constructor.setAccessible(true);
    return constructor.newInstance(args);
  }

  static Object member(Object value, String name) throws Exception {
    var m = value.getClass().getDeclaredMethod(name);
    m.setAccessible(true);
    return m.invoke(value);
  }

  static Object quad(float[] xyz, int hidden) throws Exception {
    return record(QUAD, xyz, new float[8], 0f, 0f, 1f, hidden, Integer.MAX_VALUE);
  }

  static Object fragment(int owner, Object face) throws Exception {
    return record(FRAGMENT, owner, false, false, List.of(face));
  }

  static List<?> bake(List<?> fragments) throws Exception {
    var m = ShellRenderer.class.getDeclaredMethod("validateOcclusion", List.class);
    m.setAccessible(true);
    return (List<?>) m.invoke(null, fragments);
  }

  static Object face(Object fragment) throws Exception {
    return ((List<?>) member(fragment, "faces")).getFirst();
  }

  static boolean duplicate(ShellVoxelState s, int owner, Object q) throws Exception {
    var m =
        ShellRenderer.class.getDeclaredMethod(
            "duplicateVisible",
            ShellVoxelState.class,
            int.class,
            int.class,
            QUAD,
            boolean.class,
            float.class);
    m.setAccessible(true);
    return (boolean) m.invoke(null, s, 2, owner, q, false, 0f);
  }

  @Test
  void matchingCornersMayHaveDifferentWinding() {
    assertTrue(
        ShellFaceOcclusion.sameSurface(PLANE, new float[] {1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 1, 0}));
  }

  @Test
  void nearbyRotatedOrSmallerFacesCannotHideEachOther() {
    var tilted = PLANE.clone();
    tilted[11] = .0625f;
    assertFalse(ShellFaceOcclusion.sameSurface(PLANE, tilted));
    var small = PLANE.clone();
    small[3] = .5f;
    assertFalse(ShellFaceOcclusion.sameSurface(PLANE, small));
  }

  @Test
  void neighboringOriginsDoNotOccludeUnmatchedTransformedFaces() throws Exception {
    var offset = PLANE.clone();
    for (int i = 0; i < 4; i++) offset[3 * i + 2] += .0625f;
    var baked =
        bake(List.of(fragment(0, quad(PLANE, 1)), fragment(1, quad(offset, Integer.MAX_VALUE))));
    assertEquals(Integer.MAX_VALUE, member(face(baked.getFirst()), "hiddenBy"));
  }

  @Test
  void duplicateFaceReappearsWhenItsEarlierOwnerIsMissing() throws Exception {
    var baked =
        bake(
            List.of(
                fragment(0, quad(PLANE, Integer.MAX_VALUE)),
                fragment(1, quad(PLANE, Integer.MAX_VALUE))));
    assertEquals(1, ((List<?>) member(baked.get(1), "faces")).size());
    var later = face(baked.get(1));
    var shell = new ShellVoxelState();
    assertTrue(duplicate(shell, 1, later));
    shell.remove(0, 2);
    assertFalse(duplicate(shell, 1, later));
  }

  @Test
  void differentMaterialMustNotSuppressTheOtherPass() throws Exception {
    var baked =
        bake(
            List.of(
                fragment(0, quad(PLANE, Integer.MAX_VALUE)),
                fragment(1, quad(PLANE, Integer.MAX_VALUE))));
    var shell = new ShellVoxelState();
    shell.replace(0, 2);
    assertFalse(duplicate(shell, 1, face(baked.get(1))));
  }
}
