package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;

import com.taremon.shores.entity.ModularBody;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.Entity;
import org.junit.jupiter.api.Test;

class ColonyConnectionCache077Test {
  @Test
  void unchangedColonyReusesMeshAndNetworkShapeChangeRebuildsIt() throws Exception {
    net.neoforged.fml.loading.LoadingModList.of(
        java.util.List.of(),
        java.util.List.of(),
        java.util.List.of(),
        java.util.List.of(),
        java.util.Map.of());
    net.minecraft.SharedConstants.tryDetectVersion();
    net.minecraft.server.Bootstrap.bootStrap();
    var e = Beta3245NativeBiologyParityTest.bare(ModularBody.class);
    var accessorField = ModularBody.class.getDeclaredField("NODES");
    accessorField.setAccessible(true);
    @SuppressWarnings("unchecked")
    var accessor = (EntityDataAccessor<String>) accessorField.get(null);
    var item = new SynchedEntityData.DataItem<>(accessor, "[[0,0,0,0,1]]");
    var items = new SynchedEntityData.DataItem<?>[accessor.id() + 1];
    items[accessor.id()] = item;
    var data = Beta3245NativeBiologyParityTest.bare(SynchedEntityData.class);
    Beta3245NativeBiologyParityTest.set(SynchedEntityData.class, data, "itemsById", items);
    Beta3245NativeBiologyParityTest.set(Entity.class, e, "entityData", data);
    var first = e.renderConnections();
    assertEquals(2, first.size());
    for (int frame = 0; frame < 1000; frame++) assertSame(first, e.renderConnections());
    var metrics =
        (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
    if (metrics.isThreadAllocatedMemorySupported()) {
      metrics.setThreadAllocatedMemoryEnabled(true);
      long thread = Thread.currentThread().threadId(),
          before = metrics.getThreadAllocatedBytes(thread),
          start = System.nanoTime(),
          sum = 0;
      for (int frame = 0; frame < 20000; frame++)
        sum +=
            System.identityHashCode(
                com.taremon.shores.biology.AnemoneStolons.connections(e.renderNodes()).getFirst());
      long oldNanos = System.nanoTime() - start,
          oldBytes = metrics.getThreadAllocatedBytes(thread) - before;
      before = metrics.getThreadAllocatedBytes(thread);
      start = System.nanoTime();
      for (int frame = 0; frame < 20000; frame++)
        sum += System.identityHashCode(e.renderConnections().getFirst());
      long newNanos = System.nanoTime() - start,
          newBytes = metrics.getThreadAllocatedBytes(thread) - before;
      System.out.println(
          "STOLON077_COMPONENT_ONLY calls=20000 old_ns="
              + oldNanos
              + " cached_ns="
              + newNanos
              + " old_allocated_bytes="
              + oldBytes
              + " cached_allocated_bytes="
              + newBytes
              + " checksum="
              + sum);
    }
    item.setValue("[[0,4,0,0,1]]");
    var changed = e.renderConnections();
    assertNotSame(first, changed);
    assertEquals(6, changed.size());
    assertSame(changed, e.renderConnections());
  }
}
