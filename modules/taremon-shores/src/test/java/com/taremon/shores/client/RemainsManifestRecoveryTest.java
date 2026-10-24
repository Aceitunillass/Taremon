package com.taremon.shores.client;
import java.io.StringReader;
import java.lang.reflect.*;
import java.util.Map;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RemainsManifestRecoveryTest {
  private ResourceManager resources(String json) {
    return (ResourceManager)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{ResourceManager.class},
        (p,m,a)->{if(m.getName().equals("openAsReader"))return new java.io.BufferedReader(new StringReader(json));throw new UnsupportedOperationException(m.getName());});
  }
  @Test void failedManifestIsNeverPublishedAsPartialSuccessAndReloadCanRecover()throws Exception{
    var model=java.util.Arrays.stream(CarcassRenderer.class.getDeclaredClasses()).filter(c->c.getSimpleName().equals("Model")).findFirst().orElseThrow();
    var counts=model.getDeclaredMethod("counts");counts.setAccessible(true);
    try{
      CarcassRenderer.reload(resources("{\"valid\":2,\"invalid\":\"oops\"}"));
      for(int i=0;i<2;i++){
        var failure=assertThrows(InvocationTargetException.class,()->counts.invoke(null));
        assertInstanceOf(IllegalStateException.class,failure.getCause());
        assertTrue(failure.getCause().getMessage().contains("taremon_shores:biology/remains_manifest.json"));
      }
      CarcassRenderer.reload(resources("{\"valid\":2}"));
      assertEquals(Map.of("valid",2),counts.invoke(null));
    }finally{CarcassRenderer.reload(null);}
  }
}
