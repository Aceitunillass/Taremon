# Taremon Shores 0.7.4 — auditoría del escalar de hábitat

BUILD_ID: `0.7.4-20261019-HABITATAUDIT`.

## Diagnóstico confirmado

El indicador se presentaba como una evaluación del hábitat, pero mezclaba perfiles completos de la simulación con aproximaciones. El arreglo de la gaviota en 0.7.3 evitaba el 100 bajo el agua, sin resolver esa inconsistencia de fondo.

1. **Gaviota:** la versión inicial sólo consultaba temperatura. El hotfix posterior añadía inmersión y espacio, pero pasaba alimento desconocido como cero; el perfil convertía ese cero en su valor de respaldo 0,35. Ese resultado no era una evaluación completa del alimento.
2. **Esponja:** el escalar tenía otra fórmula. Omitía oxígeno, cambiaba el alimento mixto por detritus y añadía una condición de soporte distinta de la evaluación fisiológica del individuo. Ahora ambos llaman a `SpongeHabitat` con la fórmula original del individuo.
3. **Depredadores:** el indicador entregaba zooplancton como presa genérica a morphs cuyo perfil espera masa de presas concretas. Un murex no debe mejorar su alimentación porque aumente el zooplancton. La presa desconocida ya no se sustituye por otro recurso.
4. **Refugio vivo:** se pasaba siempre cero. Ahora se consulta el índice existente de forma sólo lectura. Si todavía no está disponible en ese intervalo, se indica falta de datos; el HUD no fuerza un recorrido de todos los participantes.
5. **Disponibilidad y medio:** un filtro global exigía profundidad y luz acuáticas incluso a una gaviota en tierra. Las algas y el coral usaban humedad como sustituto de agua. Ahora se comprueban las entradas de cada perfil y el contacto real con agua, incluido el oleaje.
6. **Ballena:** el perfil ya excluía el oxígeno disuelto como limitante, pero la adquisición de datos se detenía esperando ese dato. Se elimina esa dependencia del muestreo y la validación de su hábitat; no se elimina la respiración ni la necesidad de aire.
7. **Plancton y simbionte:** no existe un perfil ecológico completo equivalente al de la fauna. La dinámica agregada del plancton usa agua, luz, nutrientes, respiración, recursos, amenaza y estado; no incorpora actualmente un sobre completo de preferencias de temperatura/salinidad. El simbionte informa salud × luz. Sus porcentajes genéricos en el escalar eran engañosos y se retiran.

## Qué hace ahora el indicador

`GuideHabitatAssessment` selecciona explícitamente el evaluador correspondiente a cada morph. Las entradas desconocidas mantienen ese estado. Sólo los resultados con todas las entradas requeridas por **su perfil implementado** se muestran como porcentaje. Los demás se registran en `unassessed`, con los motivos, y aparecen como `?` cuando hay espacio en el HUD. La cabecera informa cuántos perfiles se han evaluado y cuántos están incompletos. No se publica un cero numérico para representar datos ausentes.

La gaviota sumergida profundamente o bloqueada puede descartarse con un cero conocido aunque falte la prospección de alimento. Una restricción física decisiva basta para descartar ese lugar.

El indicador describe **un adulto de referencia con genes base en el punto consultado**. No representa a cada individuo, sus crías, sus recuerdos, su amenaza percibida o su ruta. La ficha del individuo conserva su etapa y genoma. Una puntuación del perfil fisiológico no garantiza paso, acceso a una presa, colocación de una colonia o espacio para su geometría. Las comprobaciones de asentamiento, contacto con huéspedes y navegación siguen siendo sistemas adicionales.

| Grupo | Evaluador utilizado | Entradas relevantes del perfil existente |
|---|---|---|
| Morphs costeros | HabitatProfiles | Temperatura, humedad/agua, oxígeno, salinidad, profundidad, luz, dieta; sustrato/refugio según morph |
| Fauna móvil y equinodermos | FaunaHabitat | Temperatura, humedad/agua, profundidad, salinidad, luz, dieta/presas; sedimento o estructura cuando corresponde; oxígeno excepto ballenas |
| Cnidarios | CnidarianHabitat | Temperatura, humedad/agua, oxígeno, salinidad, profundidad, luz, zooplancton y soporte para pólipos |
| Algas y coral | SettlementHabitat.physicalScore | Agua, soporte, temperatura, salinidad, oxígeno, minerales, luz y profundidad |
| Gaviota | HabitatProfiles.gull | Temperatura, aire/inmersión, espacio corporal y acceso a alimento; referencia sin amenaza individual |
| Esponja | SpongeHabitat compartido | Agua, temperatura, profundidad, salinidad, oxígeno y alimento mixto |
| Plancton y simbionte | Sin porcentaje integral disponible | `?`; no se inventa un perfil ni se confunde un recurso con todo el hábitat |

## Límites que siguen abiertos

- No se han añadido preferencias nuevas de temperatura/salinidad al plancton ni reemplazado salud × luz del simbionte en su diagnóstico individual: hacerlo modifica su modelo biológico y necesita calibración ecológica. Este hotfix elimina su falsa puntuación integral del escalar, no simula que ese trabajo ya exista.
- La prospección de presas accesibles depende del organismo, sus capacidades, tamaño, sentidos y obstáculos. El HUD no crea un animal ni escanea el mundo para rellenar ese dato. Los perfiles que lo necesitan quedan incompletos en el escalar mientras no exista una prospección válida. Los animales conservan sus sensores reales y pueden alimentarse; `?` no altera su IA.
- El soporte del punto de referencia se toma del bloque inferior; no es una búsqueda exhaustiva de caras de asentamiento o huéspedes vivos en toda la celda.
- El índice de cobertura es el ya existente. Su reconstrucción por la simulación sigue recorriendo participantes una vez por intervalo; este hotfix evita que una petición del HUD la dispare, pero no rediseña ese índice.
- No hay cambios en modelos, texturas, sprites, movimiento o tasas biológicas. La excepción funcional es retirar la espera del oxígeno disuelto para el muestreo de hábitat de las ballenas.
- No se ha comprobado de nuevo la latencia del inspector en el mundo del usuario ni se promete un tiempo de carga. Se conservan los arreglos de 0.7.3.

## Validación

- Compilación Java 21 / NeoForge 21.1.249 y JAR de Shores: correctos.
- **62 pruebas focalizadas: 0 fallos, 0 errores, 0 omitidas.** 15 del evaluador del escalar, 10 de perfiles existentes, 12 de catálogo y 25 de protocolo/precarga del inspector.
- `architectureCheck`: correcto.
- Auditoría de los cinco JAR de producción: 6.012 recursos, 1.981 JSON y 628 referencias de recursos comprobados, sin errores.
- Los **5.898 archivos de assets** son idénticos byte a byte a 0.7.3. La única modificación de recursos es la versión en `neoforge.mods.toml`.
- Core 2.0.7, Biology 2.3.2, Environment 2.0.8, Psychology 2.0.1 y GeckoLib 4.8.4 se conservan del paquete anterior. El JAR que cambia es Shores 0.7.4.
- Evidencias: `docs/validation/0.7.4/`. No se ha iniciado el cliente ni medido FPS, TPS o latencia del mundo del usuario en esta revisión.

Las pruebas recorren todos los morphs adultos del catálogo y comprueban que cada uno se clasifica explícitamente; comparan los evaluadores compartidos con sus entradas correspondientes y verifican agua/aire, oxígeno, falta de alimento/minerales, luz ausente, cobertura desconocida y presas incorrectas. No certifican toda la simulación, las rutas o el comportamiento de cada individuo en el save.
