# Memoria saliente — especificación para integración

Estado de diseño; aún no hay migración de datos ni clases nuevas en producción.

Reutilizar AdaptiveExperience y su supresión de doble aprendizaje por intervalo, ExperienceMemory,
ConductLearning, PlaceAffinities y BiologyExtensions. Un único outcome medido alimenta el aprendizaje;
la verificación de GoalExecution no es una segunda recompensa biológica.

## Episodio y asociación

Un episodio conserva ID único, actor y scope (dimensión/Anchor/individuo), tiempo de simulación,
acción/objetivo tipados, estímulos realmente percibidos, resultado, valencia [-1,1], intensidad,
sorpresa/error de predicción, duración/repeticiones, relevancia fisiológica y consolidación.
No introducir coordenadas o identidades que el individuo no haya observado.

El episodio es evidencia; la asociación es una predicción aprendida; ConductLearning conserva
patrones de acciones. Un recuerdo positivo no borra un episodio negativo. Extinción y habituación
modifican la fuerza predictiva según evidencia posterior, sin borrar automáticamente historia conflictiva.
Un suceso excepcional puede consolidar de una vez. Repeticiones moderadas acumulan evidencia.
La generalización requiere una clave contextual explícita y predisposición, no equivalencia global
de todos los organismos del mismo gremio.

## Complejidad y presupuesto

Perfiles mínimos admiten habituación/asociación básica con C=0; C no es un interruptor de aprendizaje.
No exigir memoria episódica humana al plancton ni una entrada por partícula. El agregado conserva
estado acotado coherente con sus cohortes. Los organismos sésiles pueden usar adaptador mínimo/no-op.

Elegir límites antes de implementar y medir: máximo de episodios retenidos, asociaciones y claves de
contexto por perfil. Evicción por caducidad/relevancia con desempate estable; no borrar selectivamente
recuerdos negativos para facilitar los tests. No crear episodio por tick ni por cada evento trivial.
El coste normal de consulta es acotado por la memoria del individuo, no por la población mundial.

## Persistencia

Versionar únicamente los campos nuevos. Migración idempotente, defaults seguros y fixtures de los
NBT existentes. No serializar muestras de mundo mutables ni restaurarlas como observaciones actuales.
Conservar Morph, genoma, parentescos, pagos reproductivos, materia y los marcadores committed de escenas.
Consciousness se deriva del perfil de Morph, nunca se aprende ni se duplica como estado mutable.

## Pruebas exigidas

Un episodio intenso y varias repeticiones moderadas; coexistencia de recuerdos opuestos; habituación,
extinción y reaprendizaje; influencia contextual tanto prudente como arriesgada; aprendizaje básico C=0;
datos no percibidos inaccesibles; cambio de Anchor/dimensión; guardado/recarga de fixtures antiguos;
doble entrega del mismo outcome; memoria llena; coste acotado en poblaciones grandes.
Los parámetros de memoria cambian la evaluación subjetiva, nunca tasas físicas de daño, alimento o reproducción.
