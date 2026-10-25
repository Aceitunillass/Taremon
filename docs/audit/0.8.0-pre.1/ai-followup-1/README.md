# IA / Utility AI — seguimiento 1

Base: `769101dad37fbb5937dd16bcb0b658a98da6d590`. Continúa los lotes anteriores sin modificar arte, genomas, constantes fisiológicas/físicas, recursos o formato NBT. El Kariba no se abre ni modifica.

## Dos defectos corregidos en el código compartido

1. **Interrupción urgente descartada por umbral ordinario.** `NormalizedUtility.evaluate` marcaba como no elegible una propuesta con `hardInterrupt=true` cuando su puntuación era inferior al umbral genético. La pasada de adaptación repetía el filtro. Core solo concedía prioridad a interrupciones que hubieran sobrevivido a ambos filtros. Ahora una interrupción urgente **permitida** sigue siendo elegible: conserva su puntuación y los umbrales del genoma, sin inflarlos. Los gates de capacidades, disponibilidad y cooldown siguen excluyendo las acciones imposibles; el preflight físico continúa antes de ejecutarlas. La traza distingue `hardInterrupt` y `thresholdBypassed`.
2. **El mismo fracaso se procesaba repetidamente.** `AnimalBrain` volvía a pulsar una ejecución ya fallida si el adapter aún conservaba ese compromiso. Podía repetir recuperación, registrar otro resultado y alargar la memoria de fracaso sin una nueva decisión. La fase FAILED es terminal para ese compromiso; la siguiente aceptación deliberada crea un compromiso nuevo aunque acción y objetivo sean los mismos. Así un intento posterior vuelve a ser posible y no se convierte FAILED en bloqueo permanente. No cambian la duración del cooldown, su capacidad ni el guardado.

Estos cambios pertenecen a `anchorlib-biology`, común a los adapters que usan ese pipeline; no hay una excepción para fauna antigua/nueva ni selección alternativa por especie. La biología y los effectors siguen diferenciados por sus capacidades existentes. No se afirma que cada organismo ejecute todas las mismas acciones ni que todos los fallos de sus adapters estén resueltos.

## Pruebas nuevas y controles

Cinco tests nuevos: urgencia por debajo de umbrales de inicio/continuación; conservación de gates y cooldown; acciones ordinarias poco motivadas; segunda pasada adaptativa; fracaso único seguido de reelección del mismo objetivo. Las pruebas focalizadas antes de corregir reproducen los defectos. Los resultados finales de Gradle se registran en VALIDACION.json.

Se investigó también `+Infinity` como distancia. Una prueba existente, `Audit079Test.unknownDistanceCannotSkipApproachWatchdog`, demuestra que significa distancia aún desconocida y debe activar el watchdog, no rechazarse inmediatamente. **Se abandonan esa modificación y el test nuevo que imponía el contrato incorrecto. GoalExecution queda byte a byte igual a la base.** No se cambia ni relaja el assert existente. El log de investigación conserva ese fallo para no confundirlo con una regresión del entregable.

## Integración en Minecraft, 20 TPS, mundos QA desechables

Se ejecutan diez casos distintos sin modificar sus asserts: ocho superados y dos fallidos. La ronda ampliada de ocho casos termina correctamente. La ronda focal inicial de tres termina con salida 2 por dos tests requeridos fallidos; ese error no se oculta.

Los superados cubren ascenso/continuación de respiración, reserva de aire y compatibilidad de guardado, flotación superficial, memoria de rutas aéreas, descanso del ermitaño, liberación de cortejos sin reservas, descanso/rutas bloqueadas del cnidario y finalización de enterramiento. No equivalen a un año de simulación ni a toda la batería ecológica.

Siguen abiertos:

- `actualsafegroomispaidboundedandthreatinterruptible`: no selecciona/paga el mantenimiento esperado por el fixture. Falta distinguir elección Utility válida de una expectativa demasiado específica; no se fuerza SHELL_GROOM.
- `manualspawnoutsideanchorcanreacttorealdamage`: la reacción registra FLEE y destino, pero no llega a demostrar desplazamiento en la ventana del caso. Falta contrastar ticks/chunks de entidad y ejecución de locomoción; no se cambia velocidad ni colisión a ciegas.

**Control de ballena:** el mismo caso también pasa en una ronda con el selector anterior. Por tanto no se usa ese GameTest variable como prueba causal ni se cierra definitivamente su reporte histórico. La prueba causal del umbral es la regresión determinista de Utility; el GameTest aporta compatibilidad de esta ejecución.

El primer intento de servidor no registró casos por filtrar namespaces de holder en vez de templates. Se repitió con el filtro correcto; la selección comprobó 610 registros y los nombres pedidos. Ese arranque sin casos, aunque Gradle devolvió éxito, no se contabiliza como prueba superada.

Los demás fallos de integración de followup-121/followup-43 siguen abiertos. Cliente gráfico y 36 pruebas OpenGL no se repiten en este lote. No se atribuye ninguna mejora medida de FPS ni se añaden multiplicadores globales para ocultar bloqueos.
