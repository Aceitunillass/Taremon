# Auditoría de 227 observaciones — lote 1

Se aplican correcciones y optimizaciones verificables sobre `17db7368fda04d80a76b12171bed218e49428efb`.
El informe recibido usa `74ea3c7e69c5113bc4d324f93665c45bd74fedc5`: los **101 archivos citados coinciden byte a byte entre ambas revisiones** antes de este lote.

Este checkpoint **no afirma que existieran 227 bugs ni que toda la auditoría esté cerrada**.
Una señal de `static`, `copyOf`, `stream`, `catch` o `getEntitiesOfClass` necesita contexto.
`HALLAZGOS.csv` contiene las 227 entradas, su fuente, SHA, decisión y comprobación pendiente.
`catalogue.json` conserva el catálogo extraído del PDF para trazabilidad; no sustituye al documento original.

## Cambios aplicados

| Código / observación | Cambio | Contrato conservado |
|---|---|---|
| LocalAttention / 064 | Elimina una lista intermedia y su copia de referencias | Orden estable, foco/rotación, presupuesto y llamadas de percepción |
| ConductLearning / 089 | Reemplaza valores existentes sin copiar todas las entradas | Orden, confianza, fallos, eventos de aprendizaje, revisión y NBT |
| InspectorNetwork / 224 y BiomassInspection | Compara UUID directamente sin crear una ficha JSON por candidato | Mismo identificador histórico, recorrido, población seleccionada y stocks |
| TrendStore / 022, parcial | Ignora métricas nulas y evita overflow al normalizar extremos finitos | Fórmula/rounding ordinario, límites e historial guardado |
| LearningPolicy / 081–082 | Corrige fichero relativo sin directorio; registra el fallo de carga; fallback explícito | Calibración, límites y valores válidos |
| GridWorkConfig / 001 | Acota errores esperados y evita excepciones para claves ausentes | Configuración, dimensiones y presupuestos |
| EventAggregator / 005 y SubjectRegistry / 006 | Recuperación específica de identificadores/clases inválidos | Entradas válidas y formato persistido |
| ShellGeometry / 126 | Valida objeto JSON y `voxels` antes de acceder | Coordenadas, índices, perlas, enterramiento y fallback existente con ruta de recurso |

Son diez archivos de producción relacionados con diez entradas de la auditoría, incluyendo una atendida parcialmente. No son diez cambios de mecánicas ni diez defectos independientes: 081 y 082 pertenecen al mismo cargador. Las métricas nulas y el overflow se detectaron al investigar 022; su hipótesis de coste de streams sigue pendiente.

## Pruebas y límites

- Java 21.0.2, Gradle 8.12, NeoForge 21.1.249; cinco módulos con `-PwithPsychology`.
- `build architectureCheck` ejecutados correctamente; los cambios posteriores en Psychology y Shores tienen además sus baterías completas y ensamblado propios.
- Batería normal acumulada del código de este lote: **1.672 ejecutadas, cero fallos; 36 casos gráficos omitidos por requerir OpenGL**. No se contabilizan esos 36 como superados.
- 14 pruebas JUnit nuevas. Atención: 5.160 escenarios deterministas; aprendizaje: 8.000 transiciones comparadas con implementaciones anteriores conservadas solo en test.
- Controles negativos separados: 8 pruebas seleccionadas, cuatro fallan al restaurar los defectos de TrendStore, directorio relativo y forma JSON. Después se restauran las correcciones. No se modifican expectativas para conseguir verde.
- La selección de población compara 512 identidades con el algoritmo histórico y con la ficha mostrada; el estado guardado de biomasa queda igual.
- Recursos de producción conservados byte a byte; no se cambian texturas, modelos, animaciones, genética, física, formato de partidas ni reglas de población.
- No se ha abierto ni modificado El Kariba. No se ejecuta cliente ni se atribuye una reproducción visual nueva del parpadeo del baby sea snail.
- No se repite la batería GameTest ecológica. Los fallos de integración registrados en `../followup-43/compiled-bdbe724/` siguen abiertos; un resultado unitario verde no los cierra.

La compilación identificada por la revisión final y sus hashes se registran en `VALIDACION.json` una vez generado el checkpoint.

## Medición de asignaciones, separada de pruebas funcionales

`benchmarks/AttentionAllocation227.java` compara código anterior y actual con el contador de bytes asignados del hilo de HotSpot. Datos crudos en `benchmarks/allocations.csv`: cinco rondas, 10.000 consultas por versión/ronda y warmup previo, orden de versiones alternado; Java 21 con heap 128 MiB y dos procesadores activos.

Medianas del ahorro por consulta: 136 B con 16 candidatos, 272 B con 64, 528 B con 128 y 2.064 B con 512. Las primeras rondas muestran efectos de JIT y la muestra vacía no permite inferir mejora. Es un microbenchmark sintético de asignaciones, **no FPS, coste completo de IA ni benchmark de un mundo**.

Reproducción desde la raíz del repositorio (JDK 21; sin dependencias nuevas de runtime):

```sh
mkdir -p /tmp/taremon-attention-227
javac -d /tmp/taremon-attention-227 \
  modules/anchorlib/src/main/java/com/taremon/anchorlib/ai/DecisionBudget.java \
  modules/anchorlib-biology/src/main/java/com/taremon/anchorlib/biology/ai/LocalAttention.java \
  modules/anchorlib-biology/src/test/java/com/taremon/anchorlib/biology/ai/ReferenceLocalAttention227.java \
  docs/audit/0.8.0-pre.1/audit-227/benchmarks/AttentionAllocation227.java
java -Xms128m -Xmx128m -XX:ActiveProcessorCount=2 -cp /tmp/taremon-attention-227 \
  com.taremon.anchorlib.biology.ai.AttentionAllocation227
```

## Decisiones sobre el resto

- 9 entradas con cambio validado y una parcial; 102 conservan el contrato actual tras contrastar la señal estática. Conservar no certifica ausencia de oportunidades de rendimiento.
- 100 entradas pendientes de medición y 15 de reproducción: siguen abiertas, con siguiente comprobación en la matriz.
- No borrar registros globales de capacidades/gremios al descargar mundos, ni cachés puras de geometría. No retirar copias que sostienen snapshots inmutables o compatibilidad de IDs antiguos.
- No eliminar fences, flushes, ordenación translúcida o pasadas de órganos/ojos basándose solo en contar llamadas. Exigen perfil GPU y paridad visual con contexto gráfico.
- La lectura de recursos ya cacheada no debe convertirse en un índice nuevo de estado mundial. Mantener la autoridad de geometrías y los índices existentes.
- Los AABB locales no son escaneos de todo el mundo. Cualquier caché adicional necesita demostrar invalidación correcta, percepción equivalente y ausencia de referencias retenidas.

No se introducen bibliotecas externas, generación de IA en runtime, reescrituras en otro lenguaje ni límites que maten organismos o biomasa.
