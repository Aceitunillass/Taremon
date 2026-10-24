package com.taremon.shores.overlay;

import com.taremon.anchorlib.overlay.*;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Exports actual registry -> client cache -> CPU cube data for the optional EGL check. */
class OverlayGpuFixtureTest {
    @Test void exportActualScalarAndCategoricalMeshInputs() throws Exception {
        JsonObject fixtures = new JsonObject();
        for (String id : new String[]{"temperature", "moisture", "depth"}) {
            for (int q : new int[]{0, 128, 255}) {
                var values = new ScalarBuffer(ShoreOverlays.CELLS.count(),((ScalarMetric<?>)ShoreOverlays.REGISTRY.metric(id)).precision());
                for (int i=0; i<values.count(); i++) values.set(i, true, q/255.0);
                fixtures.add(id+"_"+q, cubes(id, "", ShoreOverlays.CELLS, values.full()));
            }
        }
        var definition = (CategoricalMetric<?>) ShoreOverlays.REGISTRY.metric("substrate");
        for (var category : definition.categories()) {
            var values = new BlockBuffer(ShoreOverlays.BOX.count());
            values.set(ShoreOverlays.BOX.index(0,0,0), 127);
            var cubes = cubes("substrate", category.id(), ShoreOverlays.BLOCKS, values.full());
            assertEquals(1, cubes.size());
            fixtures.add(category.id(), cubes);
        }
        Path output=Path.of("build/validation/overlay-cubes.json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, new Gson().toJson(fixtures));
    }
    private JsonArray cubes(String metric,String filter,OverlayGeometry geometry,byte[] bytes) {
        var client=new ClientOverlayCache(ShoreOverlays.REGISTRY);
        UUID anchor=UUID.randomUUID();
        client.context(anchor,"test:world");
        client.select(new OverlaySelection("taremon_shores",metric,filter));
        var family=ShoreOverlays.REGISTRY.metric(metric).family();
        int loaded=family==OverlayMetric.Family.CELL_SCALAR?geometry.count():geometry.box().count();
        assertTrue(client.receive(new OverlayNetwork.Snapshot("taremon_shores",anchor,"test:world",0,0,0,metric,family,1,loaded,true,geometry,bytes)));
        JsonArray cubes=new JsonArray();
        OverlayCubes.visit(client,(x,y,z,side,rgba,faces)->{
            JsonArray cube=new JsonArray();
            cube.add(x);cube.add(y);cube.add(z);cube.add(side);cube.add(Integer.toUnsignedLong(rgba));cube.add(faces);
            cubes.add(cube);
        });
        assertFalse(cubes.isEmpty());
        return cubes;
    }
}
