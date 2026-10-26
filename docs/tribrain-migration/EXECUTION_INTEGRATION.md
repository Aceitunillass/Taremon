# CP03b — dueño de ejecución y límites actuales

AnimalBrain usa una instancia de ActionExecution por compromiso y un solo GoalExecution
interno. No hay dos motores/watchdogs en paralelo. La selección aún es Utility heredada;
BrainPipeline y ActionArbiter no se han conectado. Las cuatro columnas tricerebro del
catálogo siguen NOT_MIGRATED; execution_lifecycle indica exclusivamente esta conexión.

| Ruta | Conexión al motor protegido | Pendiente |
|---|---|---|
| ArticulatedBody | Handling y acciones dentro de AnimalBehavior; el segundo paso exige motorActive | Controladores directos de defensa y todas las etapas |
| MetabolicBody y subtipos | execute dentro de AnimalBehavior/runBehavior | La entrada inmediata de hurt y otros adaptadores directos requieren unificar autoridad |
| FlightBody | La caza deja de ejecutarse tras un pulso vacío y entra en él | executeGull/executeChick aún aplican comandos iniciales; unificar ese despacho con el pulso continuo sin consumir ciclos con sondeos vacíos. Locomoción/cuidado también requieren arbitraje |
| ModularFeeding | Acciones, consumo y crecimiento voluntario dentro del callback | Fisiología continua y fases larvarias conservan sus adaptadores; verificar todas las etapas |
| SettlementFilterFeeding | Acciones de barnacles dentro del callback | Verificación exhaustiva de asentamiento/host/ciclo |
| PorousFilterFeeding | Filtrado y reciclaje finitos dentro del motor | Movimiento de propágulos y adaptación del ciclo simple al árbitro |
| CoordinatedScene | Suspende tareas de ambos actores; conserva su motor temporal y committed/detached; retira tareas al terminar | Integración global de intención y atribución de cada productor de outcomes |

La física continua (gravedad, corrientes, soporte) y el mantenimiento fisiológico siguen
en sus actualizaciones existentes. No se congelan para deduplicar un comando ni se cambian
tasas, biomasa, capacidades, genética, assets o escala visual.

## Identidad, ciclos y NBT

Cada nuevo compromiso aceptado obtiene un ID creciente. Liberarlo y guardar/recargar no
reutiliza ese ID. ExecutionLifecycle conserva la identidad completa y su último pulso;
un ciclo pagado no se repite al recargar en el mismo instante. Fallo y finalización son
terminales. Una suspensión guardada se retira al cargar porque su ruta/escena no puede
validarse a partir de callbacks serializados; exige una selección nueva. Las tareas en
curso vuelven a validar antes de mover. Los tags Version=1 anteriores siguen cargando;
los campos nuevos son metadatos opcionales y no cambian reservas/genomas/ciclo vital.

El watchdog de aproximación conserva distancia desconocida +Infinity y sus 200 ticks.
La suspensión descuenta su tiempo de progreso, sin inventar una caducidad universal para
objetivos continuos. Los plazos temporales reales se enlazarán desde el adaptador físico.

Un cambio de compromiso durante guard/motor no ejecuta ni completa el reemplazo como si
fuera la tarea vieja. El origen del pulso también protege resultados con igual acción y
objetivo pero distinta identidad. La API con origen explícito debe extenderse a los
productores asíncronos legados; no se promete que todos estén migrados ni atomicidad mundo+NBT.

## Evidencia y alcance

22 unitarios nuevos cubren motor por ciclo, pausa/revalidación, terminalidad, errores y
reentrancia, reemplazo, resultado antiguo, secuencia y guardados antiguos/nuevos. Cuatro
GameTests nuevos cubren cableado/NBT de 33 tipos de cuerpo, contacto real de conchas,
interrupción respiratoria de ambos actores y pago real de alimentación de esponja.
La matriz usa un contexto por tipo: no certifica todas las acciones, edades o estados.

Los fixtures que simulaban periodos manuales sin avanzar el reloj ahora usan
ExecutionFixture.advance (SimulationTime real), manteniendo asserts/timeouts/tolerancias.
Las primeras rondas y los controles de CP03a se conservan. Ver TEST_RESULTS y los paquetes
de evidencia para distinguir candidatos, refinamiento, casos variables y revisión validada.

Validación final: código67727b6,1759 normales, cuatro nuevos escenarios correctos;
584/621 en suite actual con37 fallos y579/617 en control CP03a con38. Los dos nombres
nuevos de mantis/hagfish pasan aislados en ambas revisiones y siguen abiertos sin causa
confirmada. Ver TEST_RESULTS y EXECUTION_*; el árbitro completo sigue pendiente.
