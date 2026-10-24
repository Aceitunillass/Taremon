# Taremon Shores — 0.8.0-pre.1

Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21 · GeckoLib 4.8.4 (external).

**Acceptance is blocked by unresolved integration-test failures; see TEST_RESULTS.md in the release report folder.**

This is a prerelease. Start with [the release report](docs/audit/0.8.0-pre.1/REPORT.md),
[build and installation instructions](docs/audit/0.8.0-pre.1/INSTALL.md), and
[the technical changelog](docs/audit/0.8.0-pre.1/CHANGELOG.md).
Use the matching five-module set. Earlier version notes below are historical.

---

# Taremon Shores — prerelease 0.7.9

Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21 · GeckoLib 4.8.4

BUILD_ID: **0.7.9-20261020-AUDIT**

**Nuevo en 0.7.9:** auditoría con 24 correcciones de IA, estados, memorias, navegación, presentación y rendimiento local. [Registro de correcciones, evidencias y límites](RELEASE_0_7_9.md).

**Nuevo en 0.7.8:** contacto físico por piezas de arrecife, rutas y tareas de crías libres, recuperación de destinos no alcanzables, movimiento físico fraccionario, orden de superficies translúcidas, tapas de barnacles visibles, sway de algas confinado y Mind desplegable con resultados reales. [Cambios, validación y límites](RELEASE_0_7_8.md).

**Nuevo en 0.7.7:** interpolación compartida de entidades sin locomoción vanilla, corrección de física fraccionaria y pausa, oclusión de conchas según sus caras reales y material transparente sin ocultación opaca. Caché de conexiones visuales de colonias. [Revisión del vídeo, validación y límites](RELEASE_0_7_7.md).

**Nuevo en 0.7.6:** Codium, Dictyota, Corallina y Cladophora turf; parcelas reales de ¼ × ¼ de bloque, convivencia procedural, mallas contiguas fusionadas, precarga y caché, reservas orgánicas y corrección de agarre durante la marea baja. [Informe, instalación y límites](RELEASE_0_7_6.md).

**Nuevo en 0.7.5:** auditoría transversal, correcciones de atribución de resultados en IA, pausa visual, límites de cachés/memoria, validación de consultas de guía, Discoveries y deriva de crías de caballito de mar. [Informe y validación](RELEASE_0_7_5.md).

**Nuevo en 0.7.4:** auditoría del escalar de hábitat, perfiles compartidos y datos incompletos explícitos. [Notas y límites](RELEASE_0_7_4.md).

**Nuevo en 0.7.2:** ayuda anidada sobre texto subrayado, biología específica por morph, Genome/Mind/History legibles, precarga, sprites de fenotipos en Discoveries y ciclo reproductivo independiente de caballitos. Consulta [las notas de esta revisión](RELEASE_0_7_2.md).

**Nuevo en 0.7.1:** sprites con contorno, mejor encuadre de adultos y crías, insignia de cría y wiki con guilds consistentes, capacidades y más enlaces. Consulta [las notas de esta revisión](RELEASE_0_7_1.md).

**Base 0.7.0:** Field guide enlazada con Anchor y Biology, búsqueda, fichas de morphs y crías, descubrimientos por jugador, sprites reales de 32×32 y ventanas informativas anidadas que se fijan tras 2,5 segundos. Los controles restantes comparten el tema del observatorio. Consulta [las notas de la entrega](RELEASE_0_7_0.md).

Se corrigen empujes pasivos y la interpolación de propágulos; los nadadores pueden superar pequeños escalones sumergidos con una ruta local comprobada. Mantas y medusas tienen un ajuste moderado de propulsión, sin modificar modelos ni texturas de criaturas.

Inspector visual con composición por guild, movilidad y etapa vital, diagramas circulares y barras, categorías pulsables, fichas y separación entre lectura normal y depuración. Corrige identidades genéricas y estadísticas normalizadas sin convertir cantidades, duraciones o unidades físicas en porcentajes.

Añade **Field Clock**: úsalo sobre el Anchor para vincularlo. Con el reloj en la mano, clic derecho abre el Anchor vinculado y clic izquierdo abre el observatorio de clima, mareas y ecología. Funciona en su dimensión, con el Anchor cargado; no fuerza chunks. La consulta remota no concede permisos de edición. Receta: reloj vanilla, lingote de cobre y fragmento de amatista, sin forma.

El observatorio registra datos reales a partir de esta actualización. No reconstruye un pasado inexistente. Usa el tiempo de simulación del Anchor, por lo que las pausas no inventan muestras. Consulta [la auditoría 0.6.2](docs/audit/0.6.2.md).

Versiones: Core **2.0.10**, Biology **2.3.5**, Environment **2.0.9**, Psychology **2.0.2**, Shores **0.7.9**. Sustituye los seis JAR del paquete anterior. Conserva identificadores y mundos existentes. Esta prerelease conserva los recursos visuales originales de las criaturas y no introduce eliminación por sobrepoblación.

## Estructura

| Directorio | Responsabilidad |
| --- | --- |
| `modules/anchorlib` | Infraestructura común, geometría, reloj, identidad, inspección y utilidades de IA |
| `modules/anchorlib-environment` | Campos ambientales, océano, clima, astronomía y render del entorno |
| `modules/anchorlib-biology` | Contratos biológicos, genética, fisiología e inspección biológica |
| `modules/anchorlib-psychology` | Addon opcional de percepción, memoria, aprendizaje y decisiones |
| `modules/taremon-shores` | Contenido jugable, ecología, fauna, audio, modelos y texturas |
| `tools/assets` | Generadores activos de recursos y límites físicos |
| `tools/graphics` | Geometría y comprobaciones de render fuera de pantalla |
| `tests` | Selección de GameTests y fixtures compartidos |
| `art/reference` | Entradas inmutables que necesitan los generadores |
| `docs` | Arquitectura, desarrollo, referencias y migración |

Cada módulo separa `src/main` (producción), `src/test` (JUnit) y `src/gameTest` (pruebas nativas). Los JAR de instalación se construyen exclusivamente con `main`; no necesitan listas acumuladas de exclusiones por versión.

## Compilar

```sh
./gradlew -PwithPsychology assemble
```

Los JAR se escriben en `modules/<módulo>/build/libs/`. Psychology sigue siendo opcional; `-PwithPsychology` lo incorpora al entorno de ejecución de desarrollo. GeckoLib se instala aparte o desde el paquete INSTALL. En Windows utiliza `gradlew.bat`.

## Comprobar

```sh
./gradlew -PnativeGraphics architectureCheck test
./gradlew -PgameTests -PwithPsychology -PgameTestDirectory=build/qa-070-fresh :taremon-shores:runGameTestServer
python3 tools/validation/source_audit.py --archives
```

Los GameTests arrancan un servidor de pruebas sin ventana. No uses un mundo personal como directorio del servidor de pruebas. `tests/gametest-namespaces.txt` mantiene la selección de regresiones; `-PgameTestNamespaces=...` permite una selección explícita. Los benchmarks quedan fuera de la batería normal.

Las pruebas gráficas de JUnit requieren EGL/OpenGL. Para las comprobaciones Python:

```sh
export TAREMON_MINECRAFT_CLIENT_JAR=/ruta/minecraft_1.21.1_client.jar
python3 tools/graphics/shrimp_geometry_qa.py
python3 tools/graphics/larval_surface_qa.py
python3 tools/graphics/juvenile_preview.py
python3 tools/graphics/shrimp_egl_qa.py
python3 tools/graphics/abyssal_glow_qa.py
python3 tools/graphics/native_anatomy_qa.py
python3 tools/graphics/carcass_anatomy_qa.py
python3 tools/graphics/surface_material_qa.py
python3 tools/graphics/jellyfish_surface_qa.py
```

Python necesita Pillow y NumPy; las dos últimas comprobaciones necesitan EGL/OpenGL y una fuente DejaVu Sans. No abren el cliente de Minecraft ni miden FPS. Ejecuta primero JUnit para exportar las poses juveniles usadas por la comprobación shrimp.

La referencia visual compartida está en `tests/fixtures/visual-baseline.jar`. Las pruebas detectan el JAR de recursos del cliente en la caché NeoForm o aceptan `-PclientResources=/ruta/client.jar`. Los resultados y gráficos nuevos se escriben bajo `build/`, no en carpetas por versión dentro del source.

## Instalar y actualizar

Cierra el juego, guarda una copia de tu partida y sustituye los JAR anteriores por el contenido de `mods/` del paquete INSTALL. No mezcles dos versiones de Shores. No se requiere un mundo nuevo.

Los bloques decorativos antiguos se convierten en aire o agua cuando se carga su chunk. El Cell Inspector antiguo y los ítems de decoración ya guardados quedan inertes y ocultos del creativo. Se conservan únicamente sus identificadores para que las partidas no tengan entradas de registro desaparecidas. El inspector actual y las conchas de animales no se retiran. Detalles: [migración](docs/migration.md).

Consulta [arquitectura](docs/architecture/overview.md), [desarrollo](docs/development/workflow.md) y [auditoría de esta entrega](docs/audit/0.6.1.md).
