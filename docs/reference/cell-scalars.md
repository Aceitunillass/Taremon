# Registrar un CELL_SCALAR — AnchorLib 2.0.0

Shores muestra un ejemplo real en `overlay/ShoreOverlays.java`. El consumer conserva el cálculo y la autorización; AnchorLib usa metadatos y callbacks. Una vez integrado un registry, añadir otra métrica no exige botones, HUD, selección de red o renderer específicos.

```java
var label = new OverlayText("overlay.example.score", "Score");
registry.register(new ScalarMetric<Context>(
    "score", label, 0, 100,
    Gradient.sequential(0xffeeeeee, 0xff153070),
    AlphaCurve.sequential(4, 96), 1,
    new OverlayText("overlay.example.low", "Low"),
    new OverlayText("overlay.example.high", "High"),
    (context, key) -> ScalarMetric.Value.present(readCachedScore(context, key)),
    (context, cursor) -> warmExistingCache(context, cursor),
    context -> availableCellCount(context)
));
```

Los tres nombres de función del ejemplo son callbacks del consumer. Retornar `Value.missing()` si todavía no hay dato: **0 disponible es un dato válido**. El rango es real, no tiene que ser 0–1. AnchorLib normaliza y cuantiza a 0–255 con máscara de disponibilidad.

Para una escala divergente usar `Gradient.diverging(cold, neutral, hot, .5)` y, por ejemplo, `new AlphaCurve(96,4,96,.5)`. El neutral point se expresa como fracción normalizada del rango; alpha está en bytes 0–255. `decimals` determina el formato HUD.

Integración inicial de un consumer (una sola vez):

1. Crear `OverlayRegistry<Context>` y `OverlayGeometry` con `BlockBox`, spacing y las claves `CellKey3D` en el orden usado por el provider.
2. Autorizar `OverlayNetwork.selectionHandler(registry.id(), ...)` y seleccionar en `OverlaySubscription<Context>`. Llamar `warm` por tick y `snapshot` con readiness, conocimiento previo, UUID/posición/dimensión del Anchor. Enviar Snapshot al player.
3. Instalar `OverlayClientBinding` con gate visual, predicate Inspector, UUID/nombre, heartbeat y sender de `OverlayNetwork.Select`; `SpatialOverlayClient.install(binding)` conecta render/HUD/cache. La lógica de item y permisos queda en el consumer.
4. Incluir `new OverlayInspectorControls(binding).add(...)` y reservar su `contentTop` devuelto para el contenido restante de la GUI.

El warmer trabaja con datos del consumer y debe respetar su presupuesto. El provider de render/snapshot lee datos cacheados. Readiness false conserva el snapshot; el predicate known evita reemplazar celdas previamente disponibles por datos aún no recuperados. Cambios de dimensión/logout limpian la vista. Una sola métrica activa por binding.

Aceptación: `OverlayFrameworkTest` añade un scalar dummy con rango distinto, genera su Button, transporta y reconstruye sus cubos usando exactamente el mismo plumbing.
