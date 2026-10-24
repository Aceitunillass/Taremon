package com.taremon.shores.client;

import java.io.*;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShellResourceRecoveryTest {
  private static ResourceProvider provider(String data) {
    return (ResourceProvider) Proxy.newProxyInstance(ResourceProvider.class.getClassLoader(),
        new Class<?>[]{ResourceProvider.class}, (proxy, method, args) -> {
          if (method.getName().equals("open")) {
            if (data == null) throw new FileNotFoundException(args[0].toString());
            return new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8));
          }
          throw new UnsupportedOperationException(method.getName());
        });
  }
  @Test void missingAndMalformedPackGeometryDoesNotCrashRendering() {
    for (String data : new String[]{null, "{", "{}", "{\"hinge\":[0,0,0],\"voxels\":[{}]}"})
      assertTrue(ShellRenderer.bake("qa_pack_shell", provider(data)).isEmpty());
  }
  @Test void reloadedResourceCanRecoverWithoutRetainingTheFailedHinge() throws Exception {
    assertTrue(ShellRenderer.bake("clam_shell", provider("{}")).isEmpty());
    ShellRenderer.clearCache();
    String real;
    try (var input = getClass().getResourceAsStream("/assets/taremon_shores/shell_growth/clam_shell.json")) {
      real = new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
    assertFalse(ShellRenderer.bake("clam_shell", provider(real)).isEmpty());
    ShellRenderer.clearCache();
  }
}
