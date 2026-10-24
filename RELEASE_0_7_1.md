# Taremon Shores — prerelease 0.7.1

Build: **0.7.1-20261019-GUIDEPOLISH**. Minecraft 1.21.1, NeoForge 21.1.249, Java 21.

## Sprites

- Los 77 sprites siguen siendo PNG RGBA de **32×32 píxeles**, obtenidos de los modelos y UV reales del mod. Ninguna imagen generativa ni textura del mundo modificada.
- El encuadre usa los píxeles ocupados: la geometría transparente y pequeños residuos lejanos ya no empequeñecen al adulto. Cámara lateral de tres cuartos para shrimp y otros cuerpos alargados.
- Las 37 crías tienen un encuadre menor y como máximo un 72 % de los píxeles de cuerpo del adulto, antes del contorno y la insignia. Es una convención de presentación de la guía, no un cambio de tamaño físico.
- Contorno de un píxel, oscuro y derivado de la paleta de cada borde. Sin suavizado; se conservan los interiores translúcidos.
- Pequeño huevo eclosionando en la esquina superior izquierda de todas las crías. No depende del fenotipo.
- Los fragmentos de las conchas respetan ahora los pivotes y rotaciones empleados por ShellRenderer. Se conserva el modelo de cada concha.
- Se eliminan residuos aislados de uno o dos píxeles alejados del cuerpo. Los grupos de fitoplancton y otras representaciones colectivas conservan sus componentes intencionados.
- El atlas sigue teniendo 512×512, sin filtrado borroso y con los mismos índices. Los fenotipos comparten el sprite base.

## Wiki

Los nombres visibles de guild ya no son identificadores internos: **Crab** agrupa hermit crab y shore crab; **Shrimp** agrupa chonky shrimp, mantis shrimp, prawn y crayfish. Se normalizan también Fish, Whale y Ray. Los identificadores persistidos de esas guilds permanecen estables.

Se corrige la asignación de **Seahorse a Syngnathid**, que existía en el registro pero no se utilizaba para él. Ya no figura como pariente de los cangrejos. La pertenencia a esa guild se obtiene del morph al cargar, sin renombrar entidades o archivos de guardado.

Cada guild tiene una página enlazada con sus miembros. Se amplían las fichas con las capacidades reales del catálogo y enlaces subrayados sobre morph, fenotipo, descubrimientos, energía, percepción, navegación, Utility AI, corrientes, reproducción y formas de locomoción/alimentación. Las capacidades son del morph; las fichas aclaran que no garantizan la misma actividad en todas las etapas vitales.

Las páginas distinguen los agrupamientos del juego de la taxonomía científica: no presentan un erizo como un molusco bivalvo ni un barnacle como un cnidario real. No se ha realizado una migración taxonómica general en este hotfix.

Los rangos ambientales y planes de recursos siguen procediendo de los mismos datos utilizados por la simulación. No se han inventado límites biológicos nuevos ni reprogramado la selección de objetivos para esta revisión.

## Validación de esta revisión

- **9 tests JUnit**, cero fallos, errores u omitidos: catálogo completo, guilds/parientes, capacidades, enlaces anidados, alimentación y contratos de PNG/atlas.
- Validación gráfica: 77 imágenes RGBA de 32×32, borde exterior transparente, 37 marcas de cría y proporción de superficie respecto al adulto.
- Auditoría de recursos: **6009 recursos**, **1980 JSON**, **628 referencias**; cinco JAR propios verificados, sin errores. El sexto JAR de instalación es GeckoLib.
- Comparación de recursos con 0.7.0: solo cambian los 78 PNG de la guía (77 sprites + atlas) y la versión de Shores. Los recursos gráficos del mundo permanecen idénticos byte a byte.
- Compilación completada con Psychology incluido. No se ha iniciado Minecraft ni repetido GameTests o benchmarks para este ajuste. Las pruebas completas históricas de 0.7.0 se conservan en su carpeta; no se atribuyen a esta revisión.

Versiones: Core 2.0.5, Biology 2.3.1, Environment 2.0.7, Psychology 2.0.1, Shores 0.7.1; GeckoLib 4.8.4.

## Instalación

Sustituye el JAR anterior de Shores por `TAREMON_SHORES_PRERELEASE_0_7_1.jar`. El paquete completo incluye los seis JAR: conserva una sola versión de cada mod. No es necesario crear un mundo nuevo.

## Reproducir sprites y comprobaciones

El source incluye `tools/graphics/guide_sprites.py`. Requiere Python, NumPy y Pillow; usa la exportación de `GuideGeometryExportTest` y un JAR cliente de Minecraft en `TAREMON_MINECRAFT_CLIENT_JAR`. La exportación generada utilizada se adjunta en esta carpeta para reproducibilidad.

```sh
./gradlew -PwithPsychology :taremon-shores:test --tests '*GuideGeometryExportTest*'
TAREMON_MINECRAFT_CLIENT_JAR=/ruta/minecraft_1.21.1_client.jar python3 tools/graphics/guide_sprites.py
./gradlew -PwithPsychology :taremon-shores:test --tests '*GuideCatalogTest*' --tests '*GuideSpriteContractTest*' :taremon-shores:assemble
python3 tools/validation/source_audit.py --archives
```
