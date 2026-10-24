# Desarrollo y mantenimiento

Usa Java 21 y el wrapper de Gradle incluido. Los módulos mantienen nombres Gradle estables aunque sus directorios físicos estén dentro de `modules/`. `-PlibraryScope=core|environment|biology|psychology|all` permite trabajar con el conjunto mínimo de bibliotecas.

1. Implementa cada cambio en su dominio y mantén la dirección de dependencias.
2. Coloca pruebas unitarias en `src/test` y pruebas que necesitan un mundo en `src/gameTest`.
3. No registres contenido de pruebas en producción ni añadas exclusiones de JAR por revisión.
4. Mantén los identificadores públicos y los recursos dinámicos salvo migración explícita.
5. Ejecuta las comprobaciones relevantes y revisa sus conteos; `BUILD SUCCESSFUL` por sí solo no demuestra que se hayan encontrado GameTests.
6. Los resultados reproducibles van en `build/reports`; no añadas builds, logs, mundos, cachés ni paquetes de entrega al source.

Los generadores de shrimp utilizan `art/reference/shrimp`, una entrada estable anterior a la reconstrucción de la malla. `tools/assets/shrimp.py` regenera el rig y el atlas actuales; `shrimp_bounds.py` regenera sus límites físicos. Las geometrías y texturas comprometidas en `src/main/resources` son las que consume el juego. La edición de esos recursos no exige ejecutar scripts históricos de actualización.

La emisión abisal conserva su shader y material propios, máscaras animadas, profundidad y límites de visibilidad. `tools/graphics/abyssal_glow_qa.py` comprueba oscuridad, visibilidad y oclusión usando el shader real.

El fixture `tests/fixtures/visual-baseline.jar` se usa exclusivamente para comparaciones de regresión. No es una dependencia de ejecución ni debe colocarse en `mods/`.

## Regeneración completa de anatomía

```sh
python3 tools/assets/shrimp.py
python3 tools/assets/baby_shrimp_reference.py
python3 tools/assets/juvenile_anatomy.py
python3 tools/assets/shrimp_bounds.py
python3 tools/assets/abyssal.py
python3 tools/assets/native_anatomy.py
python3 tools/assets/contact_markers.py
python3 tools/assets/surface_repairs.py
python3 tools/assets/carcass_detail.py
python3 tools/assets/shell_surfaces.py
python3 tools/assets/juvenile_shells.py
python3 tools/assets/baby_eggs.py
python3 tools/assets/urchin_nest_brood.py
python3 tools/assets/shell_phenotypes.py
python3 tools/assets/shell_variant_detail.py
python3 tools/assets/remains_bounds.py
```

El paso de anatomía nativa lee medidas explícitas de `art/reference/anatomy-native-pixels.json` y superficies originales de `art/reference/native-anatomy.zip`. No multiplica proporciones ni amplía los texeles de las imágenes. Añade tramos anatómicos y pinta el área nueva con píxeles nativos. Cada cara mantiene UV 1:1. El paso de cadáveres añade superficies interrumpidas y tejido expuesto; los restos conservan estructuras propias de cada grupo. Sus cajas contiguas se fusionan sin cambiar la cuadrícula ni los huecos, para no representar cada píxel con un cubo separado. La entrada inmutable `carcass-surface.zip` se usa para las familias que no se regeneran antes. Hay que ejecutar el orden completo para que las fases generadas tampoco acumulen cambios.

`native_anatomy_qa.py` verifica las geometrías nativas del grupo y 104 vistas; `carcass_anatomy_qa.py` añade 24 vistas de cuerpo/cadáver/restos y pruebas geométricas de los píxeles de borde. Las imágenes son renders de los recursos reales con shader vanilla, no capturas del juego.

Descanso/sueño cancelan únicamente propulsión y rutas activas. La corriente, la gravedad y la flotación conservan su efecto físico. No se debe inferir caminar o nadar únicamente a partir de velocidad mundial cuando el estado es de reposo.

Las ballenas adultas tienen siete bloques de longitud nativa y las crías cuatro. La gaviota, el forager fish y ambos hagfish usan reconstrucciones anatómicas independientes. Los ojos, barbas y apéndices finos conservan píxeles nativos; los restos pueden ser láminas o volúmenes con grosor nativo y UV por píxel. Los límites de colisión del cuerpo no sustituyen el volumen de culling de aletas y crestas.

`tools/graphics/juvenile_preview.py` produce las 33 vistas neonatales y comprueba la opacidad de las patas de gaviota. `shell_surface_preview.py` compone los cuerpos de oyster/urchin y sus conchas reales. Los nuevos huevos son Items con inicializadores explícitos de cría; no sustituyen el registro de huevos adultos.

`juvenile_anatomy.py` sustituye solo la cría de mantis y el caracol; la mantis anterior queda en `art/reference/juveniles/legacy-mantis`, fuera del runtime. `juvenile_shells.py` lee su entrada inmutable, mantiene IDs y número de fragmentos, pinta marcas de crecimiento y añade láminas de detalle ligadas a cada fragmento. La protoconcha de caracol es hueca y translúcida. Los 16 pasos deben ejecutarse en orden. `juvenile_shell_preview.py` representa los prefijos juveniles reales, no las continuaciones adultas.

`urchin_nest_brood.py` conserva índices, límites y estados de construcción del erizo; añade pinchos planos exteriores, conserva el púrpura también en la continuación adulta del baby y restaura un atlas independiente del nido. Las huevas mantienen sus coordenadas y mecánica.

## Independent GameTest runs

Use an unused directory for each headless GameTest run, for example
`./gradlew -PgameTests -PwithPsychology -PgameTestDirectory=build/qa-fresh-01 -PgameTestNamespaces=taremon_coordinated019_qa,taremon_reef327_qa :taremon-shores:runGameTestServer`.
The property only changes the QA game directory. It does not erase or move existing worlds. Reusing saved QA arenas produced setup failures during validation; the final isolated run passed all 71 required tests.

## Code style and audit
Production Java uses Google Java Format 1.24.0 with imports, string literals and
Javadocs retained. `.editorconfig` defines the indentation and line endings.
The 0.3.0 audit compares non-comment Java tokens before/after formatting and
records gameplay edits separately. Visual resources are compared byte-for-byte
against the approved 0.2.0 SHELLS3 delivery; only mod metadata versions change.
`python3 tools/validation/model_audit.py` checks all committed Gecko geometries.
