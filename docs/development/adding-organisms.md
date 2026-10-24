# Añadir un organismo por composición

1. Registrar Guild/Morph e ítems/entidad en el mod consumidor. Definir SpeciesDescriptor: modos, maduración/longevidad, hermafroditismo y política de attachments juveniles. Los assets permanecen en ese mod.
2. Mantener un BiologicalState por UUID. Implementar BiologicalOrganism delegando genética, lifecycle, reproducción, needs y diagnósticos al componente. Cargar/guardar sus componentes en el mismo NBT e identidad persistente.
3. Crear IntentRegistry con proveedores de candidatos. Evaluar sensores cargados en think escalonado; añadir beneficio, urgencia, coste percibido, riesgo, distancia y gates. Ejecutar solamente el candidato elegido mediante una máquina física pequeña del consumidor.
4. Registrar perfiles SuitabilityEngine con curvas/gates propios y caché invalidada al cambiar soporte/hábitat. La dieta consume recursos reales; reproducción reserva masa pagada, usa BirthBudget e identidad determinista, herencia sexual o clone+mutation, y registra el resultado antes de reintentar.
5. Elegir modo con LocomotionPlanner. La física vive en adaptadores Minecraft, separada de Utility. Exportar BiologyDiagnostics/InspectorSnapshot y movementDiagnostics; llamar BiologyExtensions sin importar Psychology.
6. Elegir animación/modelo/textura a partir de acción física, edad y fenotipo. No usar movimiento visual como prueba de que la entidad se desplazó. Probar save/load, freeze, gates, replay y costes reales.

| Nuevo animal | Capacidades y ejecución | Intents y pruebas específicas |
|---|---|---|
| Terrestre | GROUND + JUMP/CLIMB opcionales. Navegación cargada, soporte y colisiones reales. | REST, FEED, PATROL, REPRODUCE; comida local, ruta inaccesible, carcasa única, baby→adult. |
| Volador | GROUND + AERIAL. Reutilizar AerialController con Profile y Environment propios; mantener FailedDestinations/MotionProgress. | SHORT_FLIGHT/NEST específicos registrados; fases completas, ascenso real, clearance, agua según perfil, ruta fallida no repetida. |
| Anfibio | GROUND + AQUATIC. LocomotionPlanner selecciona según medio/clearance, con dos ejecutores físicos del consumidor. | FORAGE/ESCAPE/MOVE; transición tierra↔agua, oxígeno/contextos propios, freeze y ausencia de forzado de chunks. |

Ejemplo de selección compartida:
```java
var registry = new IntentRegistry<Sensors>();
registry.register("my_mod:species", (organism, sensed) -> candidates(sensed));
var decision = registry.decide(organism, sensed);
if (decision.chosen() != null) execute(decision.chosen().candidate());
```
`Sensors`, `candidates` y `execute` pertenecen al nuevo mod. Para el ave se reutiliza la infraestructura aérea; no se copia Gull AI. Para el anfibio se combinan capacidades; no se crea una tercera familia de cerebros. ShoreSpeciesProfiles y GullIntents son ejemplos de datos y oportunidades de consumidor, no dependencias de la biblioteca.
