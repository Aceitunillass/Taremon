# Arquitectura objetivo — contrato previo a CP02

Estado actual: CP03c conecta contexto, perfiles y arbitraje a las33 rutas individuales; la ejecución viene de CP03b. Migración global incompleta: faltan entradas directas y agregados/sésiles/etapas. Base original6b8b5e1. Los apartados históricos conservan su alcance original. Ver ARBITRATION_INTEGRATION.md.

## Ubicación y autoridad

Core conserva UtilityEngine, TargetKey, presupuesto y telemetría genéricos. Biology posee
el contexto animal, perfil fijo, señales de emergencia, propuestas, modulación y árbitro.
Psychology implementa memoria ampliada mediante BiologyExtensions, sin dependencia inversa.
Shores adapta sensores y efectores de las familias de cuerpos y agregados. Environment entrega
campos versionados; no se convierte en un selector de objetivos.

Tres sistemas lógicos trabajan en el hilo servidor. No se crean tres hilos ni tres selectores.
InstinctController informa necesidades y límites; DeliberativeBrain produce alternativas
permitidas mediante los proveedores existentes; BehaviorModulator aplica memoria y contexto.
ActionArbiter es infraestructura y tiene la única autoridad sobre el compromiso ejecutable.

```mermaid
flowchart TD
  C["DecisionContext: snapshot tipado"] --> I["Instinto: riesgo físico"]
  C --> D["Deliberativo: propuestas"]
  C --> S["Subconsciente: memoria y sesgos"]
  I --> A["Árbitro único"]
  D --> A
  S --> A
  A --> E["Ejecutor: motor y resultado"]
  E --> M["Consecuencias medidas y aprendizaje"]
```

## Contexto de un ciclo

Construir una vez por ciclo: identidad/Morph, tiempo de simulación y versión, perfil genético,
stats normalizados, capacidades, locomoción, relaciones pertinentes, señales fisiológicas,
sucesos críticos, percepción local válida, recursos observados, compromiso y reservas ya pagadas.
Referenciar snapshots inmutables y caches con versión; no copiar todo el mundo por decisión.
Un contexto no sobrevive a una invalidación de fuente ni se usa para ejecutar contra estado viejo.
El ejecutor comprueba existencia, contacto y pago en el mundo real antes del efecto.

BiologicalSnapshot puede formar parte del contexto. LearningFrame y suitability se derivan del
mismo conjunto de muestras, evitando las peticiones repetidas de AI-001. TargetKey se parsea una
vez al preparar cada candidato. Los diagnósticos JSON se forman después, bajo demanda.

## Riesgo y prioridades

NORMAL/ELEVATED/URGENT/CRITICAL describen riesgo derivado, no un umbral de hambre común a especies.
Una restricción física excluye acciones imposibles. Una emergencia crítica selecciona únicamente
respuestas físicamente viables a la emergencia; C y recuerdos no pueden anularla.
Una amenaza percibida o una necesidad negociable admite modulación contextual y variación individual.
Si ninguna respuesta es viable, emitir resultado explícito y fallback físico seguro; nunca inventar
un camino o convertir aceptación en éxito.

Ballena: conservar capacidad de aire, consumo y estimación de distancia/tiempo a superficie existentes.
Separar demanda urgente anticipatoria de emergencia real; invalidar ruta si cambia agua/superficie.
Gaviota: riesgo leve no invalida por sí mismo cuidado parental. Preservar transferencia finita y contacto.
Organismos sésiles: puede haber alternativas mínimas o no-op legítimos; no inventar locomoción.

## Curva canónica de Consciousness

Valor fijo del perfil de Morph, [0,1], derivado de identidad; no XP, edad, felicidad ni NBT mutable.
Si falta una decisión canónica, usar explícitamente .50 PROVISIONAL. No fallback silencioso para tipos
nuevos: el registro y test de cobertura deben exigir su perfil.

- instinto: .65 - .45*C
- deliberativo: .20 + .30*C
- subconsciente: .15 + .15*C

Suma uno. Subconsciente: .15 en C=0 y .30 en C=1. Solo influencias negociables.
No sumar ciegamente peligro físico, utilidad y memoria como si tuvieran las mismas unidades.
El arbitraje debe documentar cómo transforma cada dominio numérico, tras aplicar restricciones.
La curva es un contrato de diseño de Taremon; no una medida científica de experiencia subjetiva.

## Ejecución

Estados lógicos: PROPOSED → READY → RUNNING → COMPLETED/FAILED/ABORTED.
RUNNING puede pasar a SUSPENDED; solo se reanuda mediante nueva validación y sin repetir efectos pagados.
Un episodio suspendido conserva objetivo tipado, versión del compromiso, expiración, progreso y
marcadores de consecuencias. La pila de suspensiones debe ser acotada, no un historial infinito.
Un nuevo objetivo usa un identificador diferente. El resultado terminal es terminal para ese identificador.

Conservar GoalExecution y su watchdog (+Infinity sigue significando distancia desconocida).
No confundir READY con completar; no duplicar recompensas de verificación y consecuencias medidas.
El ejecutor avanza exactamente un motor compatible por ciclo. Las escenas coordinadas deben obtener
autoridad a través del mismo árbitro y conservar sus eventos de contacto committed/detached.
Los efectos continuos se contabilizan por intervalo de simulación; los discretos, por evento confirmado.

## Cadencias y eventos

Fisiología mantiene su delta físico existente. El scheduler de decisiones puede espaciar sensores y
propuestas, con fases por individuo y caches versionadas. Daño, pérdida de soporte y urgencia respiratoria
invalidan la decisión pendiente y activan una evaluación barata sin esperar el barrido completo.
Pausa y velocidad del Anchor se conservan; no avanzar aprendizaje o efectos dos veces por un evento.
Fuera de Anchor se conserva la capacidad física local sin inventar pools celulares disponibles.

## Migración horizontal

1. Inventariar registries, etapas, controladores laterales y escenas; completar baseline.
2. Probar contratos genéricos y autoridad de emergencia sin conectar parcialmente especies.
3. Adaptar todas las familias técnicas y reemplazar autoridad en todas las entradas, incluidos
   daño, escenas, reproducción, forrajeo local y agregados. No declarar producto migrado en modo mixto.
4. Validar cobertura dinámica por tipo/estado y snapshots diferenciales de fisiología, materia,
   genética y guardado. Solo entonces retirar selecciones redundantes y medir rendimiento.

Criterio para CP02: contratos numéricos y tipos revisables con tests. Para CP04: todas las rutas de
AI_COVERAGE verificadas en runtime y ausencia de autoridad antigua independiente. Este diseño por sí
solo no cumple ninguno de esos checkpoints.

## Implementación CP02b

- DecisionContext: valores inmutables, ámbito/tiempo/revisiones, genética/stats/capacidades,
  percepción local (16), recursos observados (32) y vistas de asociaciones (48), además
  de señales fisiológicas tipadas. No contiene mundo, entidades ni NBT mutables. CP03a conecta
  BiologicalInputs al registro existente; faltan ámbito/revisiones/señales físicas completos.
  No hay benchmark nuevo ni reducción de CPU/FPS declarada.
- InstinctSignals: una evaluación por peligro; NORMAL/ELEVATED/URGENT/CRITICAL, riesgo
  objetivo, tiempo hasta daño en ticks de simulación y acciones de respuesta del adaptador.
  Las observaciones críticas no se pueden degradar desde el controlador o el modulador.
- BrainPipeline: tres funciones puras sobre el mismo objeto de contexto; no crea threads.
- ActionArbiter: filtra inviables y respuestas a la emergencia antes de ponderar valores
  de acción normalizados. Reutiliza UtilityEngine.select y su histéresis para negociables.
  Con varios críticos prioriza plazo físico más próximo, luego riesgo y tipo estable.
  Si no existe respuesta viable, devuelve NO_FEASIBLE_ACTION; el adaptador debe aplicar
  su fallback físico explícito, sin fingir éxito ni inventar una ruta.
- ActionExecution: PROPOSED/READY/RUNNING/SUSPENDED/COMPLETED/FAILED/ABORTED. Reutiliza
  GoalExecution; deduplica el avance por instante de simulación y mantiene terminalidad.
  La suspensión pausa su watchdog de progreso, no la caducidad física del objetivo.
  Reanudar exige validación; objetivo perdido o caducado no se ejecuta.

**Decisión canónica confirmada por el usuario (2026-10-27): subconsciente neutral sin penalización basal.**
Los tres valores negociables comparten un dominio previsto de valor de acción: I y D en [0,1];
S es un **ajuste contextual firmado** en [-1,1], no un tercer voto de utilidad positiva.
Para cada propuesta elegible, primero se aplican puertas físicas y emergencias; después:

- `A = wI + wD` (peso conjunto de las dos valoraciones activas).
- `base = (wI*I + wD*D) / A` si `A > 0`; si `A = 0`, `base = 0`.
- `modificador = wS*S`.
- `Score = clamp01(base + modificador)`.

El peso del subconsciente sigue siendo .15 en C=0 y .30 en C=1, incluso cuando S=0.
Si no hay aprendizaje contextual pertinente (`S=0`), el subconsciente se **abstiene**
sin deprimir las valoraciones activas. Cuando `I=D`, entonces `Score=I` en cualquier C
con `A>0`; cuando `I != D`, C puede cambiar la selección al alterar su equilibrio relativo.
Una memoria positiva o negativa puede alterar la utilidad proporcionalmente a `wS`, con
saturación dentro de [0,1]; una emergencia física crítica sigue prevaleciendo.

No se combinan medidas físicas brutas con scores. La curva por defecto conserva los
pesos canónicos del perfil y se puede inyectar una curva lineal por extremos normalizados,
pero **no** la antigua fórmula `clamp01(wI*I + wD*D + wS*S)`, que penalizaba una
propuesta sin recuerdo únicamente por reservar peso al subconsciente. Los umbrales de acción,
la fisiología y las tolerancias de tests no se modificarán para compensar este cambio.
Ejemplo: I=D=.80, S=0: antes C=0 daba .68 y C=1 daba .56;
ahora ambos dan .80.

ActionExecution evita doble pulso/terminalidad dentro de su instancia; no promete una
transacción distribuida de mundo/guardado. Pagos discretos, compensación, NBT y evidencia
committed de escenas deben enlazarse a los contratos existentes en CP03. Las fuerzas físicas
continuas (gravedad/corrientes incluso descansando) no son una segunda decisión conductual.

## CP03b — ejecución conectada, candidato en validación

AnimalBrain es ahora el dueño de ActionExecution y de su único GoalExecution interno.
Cada compromiso mantiene identidad propia, terminalidad y marca del ciclo ejecutado;
volver a pulsar el mismo instante no ejecuta de nuevo el motor. La validación física
sigue precediendo al motor y la verificación sigue requiriendo hechos del cuerpo.
Una sustitución síncrona de objetivo, suspensión o escena impide atribuir resultados al
reemplazo. Los motores compuestos consultan motorActive entre pasos que puedan ceder control.

Los efectores de ModularFeeding, SettlementFilterFeeding, PorousFilterFeeding y la caza
de FlightBody pasan al callback protegido. ArticulatedBody y MetabolicBody ya usaban ese
callback. Las escenas mantienen su propio motor temporal: suspenden tareas al empezar y
las retiran al terminar para exigir nueva selección. committed/detached y pagos de contacto
se conservan, sin nuevo controlador que compita por el mismo cuerpo.

CommitmentSequence y ExecutionLifecycle son metadatos opcionales aditivos bajo el mismo
DecisionPipeline Version=1. Un tag antiguo sigue cargando. Terminalidad y LastPulse no se
reproducen tras recarga; una tarea suspendida se retira y exige nueva selección porque
la coreografía y referencias de mundo no se persisten. Una tarea en curso vuelve a validar
su objetivo antes de mover. No se añade atomicidad entre mundo y NBT ni ledger distribuido.

No se asigna una caducidad arbitraria a objetivos continuos: conservan watchdog de aproximación.
Los plazos de objetivos temporales deben proceder del adaptador físico al conectar el árbitro.
BrainPipeline/ActionArbiter siguen pendientes; no hay migración global ni adaptación de cohortes.
