# Riesgos residuales y reproducción

## R01 — P1 / aceptación bloqueada: integración ecológica ampliada

La ejecución completa anterior a A19 registra 121 fallos de 607 pruebas (486 pasan), sin crash. La selección antigua omitía numerosas namespaces. Al ejecutarlas aparecen fallos de alimentación, asentamiento, descanso, substrato, hábitat, reproducción y vuelo, además de contratos de pruebas antiguos. No hay evidencia suficiente para atribuirlos todos a fixtures ni todos a producción. Muchos ya fallan en la comparación parcial de la base; esto no demuestra por sí solo que todos sean heredados.

Reproducción en arena nueva:

```sh
bash gradlew :taremon-shores:runGameTestServer -PgameTests -PwithPsychology -PgameTestDirectory=/ruta/nueva
```

Los métodos concretos, mensajes y archivos están en GAMETEST_FAILURES.md y los logs entregados. Se conservan las aserciones para continuar la investigación. Algunas fixtures llaman directamente a otros métodos GameTest; por ello un mismo comportamiento puede producir varios fallos con nombres distintos. Las fixtures que limpian únicamente al tener éxito pueden dejar Anchors activos para siguientes lotes: es una fuente posible de interferencia, todavía no demostrada para cada fallo.

## R02 — P0 descubierto y corregido: centinela de celda

La ejecución ampliada abortó con `BiologyStore.cell -> SpatialEcosystem.scan -> ArticulatedBody.senseOpportunities`. El fix A16 rechaza las claves negativas en `AnchorGeometry.index`. Las regresiones específicas verifican el defecto y la preservación de índices válidos; la repetición del conjunto ampliado se informa en TEST_RESULTS.md. No se considera cerrada una prueba que no haya terminado.

## R03 — compatibilidad de la partida concreta

El mundo «El Kariba» no forma parte de los adjuntos de esta ejecución. No se modificó ni se probó. Hay verificaciones de serialización, UUID y cuatro comparaciones NBT exactas, y ciclos reales de guardado/recarga de arenas (tres históricos y dos con la revisión final), pero no validación de todos los mods/datos de ese perfil. Repetir instalación y rollback en copia; los cinco JAR anteriores deben conservarse fuera del directorio mods.

## R04 — rendimiento del portátil y estrés largo

Los benchmarks no miden la GTX 1050 ni la caída concreta de FPS al entrar/salir del abismo. No se midieron memoria/VRAM durante horas ni un año de simulación. No se quitaron entidades, genética o frondas para esconder el coste. Mantener el protocolo de cámara fija y JFR descrito en PERFORMANCE.md.

## R05 — validez visual amplia

Se preservaron todos los assets artísticos y shaders. Las comparaciones nativas y capturas cubren escenarios concretos, no todas las combinaciones de resource packs, fenotipos, poses y ángulos. Las optimizaciones no demostradas equivalentes quedaron aplazadas, documentadas en REPORT.md.

## A19 — ciclo de inicialización corregido

El arranque frío adicional encontró un crash al precargar GuideCatalog. Está reproducido contra el JAR original y corregido con regresiones de classloader y build limpio. Los ciclos gráficos posteriores y sus límites figuran en TEST_RESULTS.md. La suite ampliada de 607 se ejecutó antes de esta última corrección privada y no se presenta como repetida después.
