# Registrar un BLOCK_CATEGORICAL — AnchorLib 0.5.0

Cada posición relativa de bloque produce una **máscara**, no una categoría dominante. Hasta ocho bits; devolver 0 omite el bloque y `BlockOverlayCache.UNAVAILABLE` conserva el dato previo sin forzar carga.

```java
registry.register(new CategoricalMetric<Context>(
    "material", new OverlayText("overlay.example.material", "Material"),
    List.of(
        new CategoricalMetric.Category("a", new OverlayText("overlay.example.a", "A"), 1, 0xEDB077),
        new CategoricalMetric.Category("b", new OverlayText("overlay.example.b", "B"), 2, 0x356334)
    ),
    96,
    (context, x, y, z) -> readLoadedBlockMask(context, x, y, z)
));
```

`readLoadedBlockMask` es del consumer: usar sólo chunks ya cargados, consultar los tags/valores concretos y combinar todos los bits aplicables. AnchorLib no conoce materiales ni ecología. La geometría categórica es `new OverlayGeometry(box, 1, new long[0])`; no depende de EnvironmentalCell.

Compartir `OverlaySubscription`/`OverlayClientBinding`/`OverlayInspectorControls` con los escalares. El registry genera el grupo y sus filtros, selección/HUD/network y renderer. Seleccionar un filtro cambia el mesh, conservando las máscaras cliente; un bloque con máscara 3 aparece con A y con B, cada uno con su RGB exacto.

El consumer entrega un `IntPredicate contains` que excluye las posiciones fuera del volumen real antes de consultar el provider. El survey inicial usa 2048 lecturas por tick compartidas para todos los viewers del mismo contexto/métrica. Una vez completo no vuelve a escanear sin invalidación. Context y BlockBox deben permanecer estables para la vida de la caché.

Conectar a los eventos existentes:

- `registry.invalidate(context, relativeX, relativeY, relativeZ)` para un bloque cambiado.
- `registry.invalidateColumns(context, minX, minZ, maxX, maxZ)` al cargar/descargar un chunk.
- `registry.invalidateAll()` al recargar clasificación/tags.
- `registry.removeContext(context)` / `removeContexts(...)` al eliminar Anchor o descargar dimensión.

El provider es exclusivamente server-side y no se llama por frame. El cuerpo binario usa índice relativo de 24 bits + máscara de 8 bits: 4 bytes/entrada, máscara 0 = eliminación. Hay límite de 260000 bloques por BlockBox y validaciones de payload. El primer snapshot es full; después se mandan revisiones/deltas. Los cubos se dibujan con side .98 e inset .01, en un VBO con ordenación de transparencias y sin caras internas entre bloques que pertenecen al filtro.

Shores aporta un consumidor real en `ShoreOverlays`: bitmask Substrate, tags intactos, bounding box 63³ y predicate exacto del Anchor (202419 bloques). Sus hooks están en `EnvironmentEvents`; los GameTests comprueban los siete filtros, multitag, omisiones, cambios reales de bloques y ausencia de chunk forcing durante el survey.
