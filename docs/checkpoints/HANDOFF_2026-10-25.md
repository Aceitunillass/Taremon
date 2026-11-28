# HANDOFF — checkpoint final de Taremon
Fecha: 25 de octubre de 2026 (Europe/Madrid). Transferencia documental; no implementa funcionalidades.
Repositorio privado: https://github.com/Aceitunillass/Taremon

## 1. Punto canónico de recuperación
- Rama de este checkpoint: `checkpoint/2026-10-25-final-handoff`. Su commit que añade este HANDOFF es el checkpoint documental: resolverlo con `git rev-parse HEAD` tras descargar esta rama. No confundirlo con la revisión binaria.
- Main comprobado antes del checkpoint: `6b8b5e1edc0b83c379a19cf1098916472872f1cd` (informe REPORTS2).
- Último código compilado y verificado / manifiestos de los cinco JAR: `d7dacb8b05c3f00535274200b3cc94441509e956`, rama `reports2`; árbol `d91ce3ab5ed3f0ad7a44f2b2b83c7a1b2d77fa84`.
- Base anterior: `8baed8478ae38c2aa2a1fb01c881046ce26af932`; producción REPORTS1: `04a66034306a59b3192f2db7c97fe86e31be07d7`.
- `reports2-candidate` en `038956ab4227cd4e330b9c23000b47159e1a9f6d` contiene un experimento descartado de ordenación del oleaje. NO fusionarlo ni usarlo como entrega.
- `reports2-recovery` en `4dbcbb279449a8b784a2eb15a9e7a5d0347fab05` conserva trabajo intermedio de recuperación. No sustituye al código final.
- Este checkpoint se crea desde main mediante un commit exclusivamente documental. No cambia main ni fusiona trabajo experimental.

## 2. Inventario y trabajo solo local
El directorio usado fue `/workspace/scratch/a20ce4a056b8/work/reports2`. Es una copia sin metadatos Git: no tiene una rama local activa. Las ramas anteriores se comprobaron directamente en GitHub.
Se compararon los hashes Git de los 11.033 blobs del árbol de main con esa copia: cero archivos existentes modificados. El único archivo ausente localmente es el informe REPORTS2 que sí existe en GitHub.
Los adicionales locales son outputs de build/validation, logs y caché Gradle; no hay código ni assets nuevos sin guardar. No deben versionarse.
Los scripts locales de arranque/toolchain (tooling/build.sh, init.gradle y HostAgent/host.jar), cachés, JDK/Gradle descargados y mundos QA son infraestructura temporal, no cambios del producto. El HostAgent solventa una peculiaridad del entorno sandbox y no debe incorporarse a los mods.
Los resultados finales, XML, logs, parche y experimento descartado están preservados en el paquete REPORTS2. Los archivos auxiliares de inventario generados para este checkpoint son reproducibles.
No se ha ejecutado otra compilación en esta tarea documental; los resultados siguientes pertenecen a la validación de la entrega REPORTS2.

## 3. Cinco módulos y validación
Minecraft 1.21.1; NeoForge 21.1.249; Java 21 (validado con 21.0.2); Gradle 8.12. Incluir Psychology con `-PwithPsychology`.

| Módulo | Versión entregada | Tests normales ejecutados | EGL |
|---|---|---:|---:|
| AnchorLib Core | 2.0.11 | 210 | 0 |
| AnchorLib Biology | 2.3.11 | 162 | 0 |
| AnchorLib Psychology | 2.0.2 | 56 | 0 |
| AnchorLib Environment | 2.0.11 | 163 | 22 |
| Taremon Shores | 0.8.0-pre.1 | 1102 | 14 |

Compilación de los cinco módulos correcta. Total 1693 normales +36 gráficas EGL, cero fallos finales. Las 36 omitidas en la tarea normal son exactamente las ejecutadas mediante nativeGraphicsTest; no son pruebas sin ejecutar. Gradle reutilizó resultados de tareas sin cambios; conservar fechas de XML y no afirmar que todos se volvieron a ejecutar en cada invocación.
Siete GameTests seleccionados superados de un registro de 617; NO se ejecutaron los 617 ni un año ecológico. No se inició cliente interactivo: EGL offscreen y servidor QA a 20 TPS.
Casos:
1. overlappingAnemoneRecoversByPhysicalStepsAndThenAttaches
2. duplicatePlacementAndLegacyOverlapKeepMatter
3. foragerAttackMovesAtEveryMaintenancePhase
4. mobileAnemoneMustReachShellBeforeAttachment
5. reefPaidBirthDoesNotDoubleChargeAndCanResumeFiltering
6. reefFilteringAccountsForTheWholeHandlingInterval
7. anOldPaidAlgalSporeCanAttachBeforeAdultHabitatBecomesSuitable

Fallos intermedios: tras retirar el experimento quedaron clases compiladas obsoletas en Environment, con dos NoSuchFieldError geometrySorts. Se eliminó el output de ese módulo y se reconstruyó sin build cache; resultado final limpio. No se rebajaron asserts ni se desactivaron tests para ocultarlo.
Control negativo: restaurar exclusivamente CnidarianSpace antiguo hace fallar el nuevo caso de recuperación porque detecta el salto; restaurar el arreglo lo supera.

## 4. Cambios de producción conservados
REPORTS2: nueve archivos frente a la base (seis producción, tres pruebas).
- CnidarianSpace.repair: sustituye setPos instantáneo (hasta dos bloques) por ruta física existente SEEK_SUPPORT.
- ModularFeeding.relocateTo: desprende soporte y fija destino de recuperación conservando identidad, genoma y materia. Pólipos móviles mantienen destino hasta contacto (distancia cuadrada 1e-8), en vez de finalizar a unos 0,316 bloques.
- ModularBody.steer: último paso al soporte limitado a distancia restante. No modifica velocidad, gravedad, corrientes ni tolerancia habitual de medusas/plánulas.
- PropaguleQuery: índice espacial efímero de solo lectura. Primeras tres consultas lineales, cuarta construye buckets auxiliares de cuatro unidades. Intersección AABB anterior exacta, exclusión UUID y respaldo lineal para coordenadas o spans no representables; no retiene posiciones entre ticks.
- SessileClearance: alcance lexical AutoCloseable/ThreadLocal del índice dentro de búsquedas de solo lectura; no mover ni consumir organismos dentro de ese alcance.
- SessileReproduction: elimina únicamente un barrido de distancias más débil ya cubierto por la comprobación AABB.
Pruebas añadidas: PropaguleQueryTest (4), ReportedMotionRegressionGameTests (3); CnidarianGameTests actualiza el contrato de reparación instantánea a recuperación física y comprueba llegada real.

Resultados concretos: anémona completa recuperación en 41 pasos, máximo 0,018047 bloques/paso y desplazamiento total 0,719107. Forager reacciona en 20 fases de mantenimiento con ataque real y ocho actualizaciones reales. Reef libera brood previamente pagado sin doble cobro y vuelve a filtrar; es una fixture controlada, no garantía de supervivencia ecológica.
Índice: 10.001 propágulos, 1.007 consultas, 71.253 candidatos; 10.071.007 es límite superior lineal, no recuento observado ni mejora de FPS.

REPORTS1 previo retenido: baby sea snail excluido del ocultamiento explícito de cabeza/ojos al retraerse/descansar; contacto físico antes de adherirse a concha; esporas macroalgales pueden establecerse en soporte libre mojado sin exigir suitability adulta y sin caducidad genérica por edad; crecimiento adulto y vida coralina intactos; UV propágulo a un texel por voxel (14 voxels, 42 quads exteriores); alimentación reef usa todo el intervalo acumulado, sin perder dt.
No se editaron bitmaps/modelos JSON en REPORTS2. 6258 assets empaquetados se contrastaron byte a byte con source; JARs sin clases QA y manifiestos d7dac....

## 5. Pendientes reales
Consultar el registro canónico completo, no sustituirlo por este resumen:
- docs/audit/0.8.0-pre.1/followup-121/RESULTADOS.md
- docs/audit/0.8.0-pre.1/followup-121/PENDIENTES.csv
- docs/audit/0.8.0-pre.1/reported-regressions-20261025/REPORTS2.md
La auditoría anterior mantiene 43 casos abiertos; no se declaran cerrados por siete GameTests focalizados. El CSV incluye diferencias de contrato/fixture y resultados variables, no todos son defectos confirmados.
Pendientes prioritarios:
- Congelamientos intermitentes del forager/ignorancia de ataques en el save real: cobertura controlada favorable, causa completa no reproducida.
- Muertes de reef tras reproducción: puesta pagada y filtrado verificados; hipoxia/inanición/interacciones prolongadas no descartadas.
- Lagazos del oleaje y giros de cámara submarina: siguen abiertos. Experimento de ordenación rechazado (costa de 75 bloques: 29 actualizaciones, 29 sorts, cero reusos). Sin mejora FPS demostrada.
- Baby sea snail: corrección de pose y pruebas existentes; todavía no verificación interactiva de todos los estados de daño, sueño y retracción del usuario.
- Establecimiento de propágulos en seis caras no revalidado íntegramente en esta ronda; siguen requiriendo soporte físico mojado libre, no biomasa gratuita.
- Prueba anual y batería integral pendientes.
Otros frentes del CSV: grooming seguro, información social y recuerdos, confianza parental, destinos por temperatura, persistencia de enterramiento, progresión de hambre/materia, fertilización bivalva, filtrado emergente, captura aérea, balance reproductivo de conchas, migración de agregados exhaustos, defensa oyster, spawn fuera de anchor variable, ping-pong de objetivos y contrato de colisión de plánulas. Investigar antes de cambiar reglas.
No afirmar que los problemas históricos de conchas, hambre, hidratación, navegación o territorios estén universalmente solucionados; contrastar su estado en informes y reproducciones.

## 6. Decisiones canónicas para la reingeniería
- Mantener límites/dirección de dependencias de los cinco módulos. No reestructurar antes de inventariar contratos, serialización y consumidores.
- Capacidades, gremio y morph justifican diferencias biológicas; nunca antigüedad de implementación ni excepciones arbitrarias de “fauna nueva/vieja”.
- Utility AI selecciona objetivos con percepción local, memoria individual, persistencia/histéresis y recuperación; ejecución debe producir consecuencias ecológicas medibles. Evitar omnisciencia y escaneos globales.
- Respetar capacidades específicas de morph (p.ej. madriguera mantis), sin borrar diferencias etológicas por compartir arquitectura.
- Conservar genética, formato de guardado, física, animaciones y aspecto salvo autorización específica; corrección debe demostrar causa y equivalencia cuando aplique.
- Regla visual: un voxel de modelo = un píxel/voxel de bloque Minecraft; no escalado global para agrandar animales.
- Los animales descansando SÍ derivan con corrientes.
- No culling, límites de población destructivos ni multiplicadores globales de comida/salud para esconder bloqueos. Conservar materia, reservas y pagos reproductivos.
- No añadir librerías externas automáticamente ni IA generativa en runtime. Priorizar hardware antiguo, consultas locales, presupuestos y cachés de invalidación correcta.
- No reinterpretar Infinity en GoalExecution: Audit079Test.unknownDistanceCannotSkipApproachWatchdog exige +Infinity como distancia desconocida.
- No modificar tests solo para ponerlos verdes. Separar error real, fixture/contrato obsoleto y caso variable.
- El Kariba nunca se abrió ni modificó en REPORTS2/checkpoint. Solo mundos QA desechables.
- El usuario autoriza continuar en GitHub; no necesita source ZIP adicional si está completo en repo. Entregar cinco JAR coherentes, no mezclar iguales versiones de distintas revisiones.
- No iniciar una reingeniería por este documento: la próxima conversación debe concretar y ejecutar su alcance con verificaciones.

## 7. Recuperación exacta en otra conversación
1. Acceder al repo privado con la conexión GitHub. No asumir que URLs anónimas de codeload funcionen (devuelven 404).
2. Obtener esta rama checkpoint y leer HANDOFF.md y AGENTS.md. Con Git autenticado:
```bash
git clone --branch checkpoint/2026-10-25-final-handoff https://github.com/Aceitunillass/Taremon.git
cd Taremon
git rev-parse HEAD
git status --short
git switch -c reengineering/architecture
```
Si no hay autenticación CLI, usar conector GitHub para refs/trees/blobs y commits; no extraer credenciales. Árbol recursivo grande: procesar internamente. Para copia reconstruida, verificar hash Git de cada blob; usar fetch_blob si fetch_file normaliza/trunca contenido. Binarios NBT: base64.
3. Leer informes completos y PENDIENTES.csv. Registrar baseline y qué casos se reproducirán; no fusionar reports2-candidate.
4. Instalar Java21 y Gradle8.12; respetar README/settings. Compilar y validar baseline antes de reingeniería:
```bash
gradle -PwithPsychology -PreleaseRevision=d7dacb8b05c3f00535274200b3cc94441509e956 build :taremon-shores:nativeGraphicsTest :anchorlib-environment:nativeGraphicsTest
gradle -PwithPsychology -PgameTests :taremon-shores:runGameTestServer -PgameTestCases=overlappinganemonerecoversbyphysicalstepsandthenattaches,duplicateplacementandlegacyoverlapkeepmatter,foragerattackmovesateverymaintenancephase,mobileanemonemustreachshellbeforeattachment,reefpaidbirthdoesnotdoublechargeandcanresumefiltering,reeffilteringaccountsforthewholehandlinginterval,anoldpaidalgalsporecanattachbeforeadulthabitatbecomessuitable -PgameTestIsolated=true -PqaTickRate=20 -PgameTestDirectory=/ruta/absoluta/QA_desechable
```
Usar releaseRevision d7dac solo al reproducir exactamente el código entregado; cambios posteriores llevan su SHA real. EULA true en directorio QA. Primera preparación requiere assets/manifest; no saltar downloadAssets en una instalación nueva. Gráficas requieren EGL disponible; si falta, marcar pendientes.
5. Conservar XML, logs, hashes de JAR y manifiestos. No confundir stdout incompleto con fallo: comprobar estado final de proceso, XML y logs Gradle/servidor. Limpiar outputs obsoletos tras eliminar clases; no excluir tests.
6. Commits pequeños en rama nueva; cambios incompletos fuera de main. Para este checkpoint no hacen falta recompilar ni aplicar parche: código ya está en GitHub.

## 8. Copias recuperables
Paquete final verificado (cinco JAR, parche, XML, logs, manifiestos, resultados):
https://chatgpt.com/library?file_id=libfile_c50f48bdb0808191a4383865bd0591aa&account_id=personal
Nombre Taremon_0.8.0-pre.1_REPORTS2.zip; usar versión 1 o posterior, NO versión 0 truncada.
Tamaño 33.070.307 bytes; SHA256 c7a9e9c9ff4be97d213dfc7d49f10c2a966455f8ddb99e4466ab670a263f3f05. Re-descarga comprobada: ZIP íntegro, CRC correcto, exactamente cinco JAR.
Source completo canónico: GitHub d7dac... más documentación de main/checkpoint.
Archivo antiguo de recuperación si fuera imprescindible reconstruir: Biblioteca Taremon_0.8.0-pre.1_AUDIT121_SOURCE.zip, library_file_id libfile_476cc6fa44848191bc0820d87db6dda1 (no sustituye al repo actual; cotejar blobs y recuperar diferencias).
Esta entrega crea además una copia independiente de HANDOFF.md en Biblioteca. El recibo/enlace de esa copia y el SHA del commit documental figuran en el mensaje final de transferencia.
