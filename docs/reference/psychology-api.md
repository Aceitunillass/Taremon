# AnchorLib Psychology 2.0.0

API mínima para Genome + Experiences + Memory + Learning → futura personalidad desarrollada. No constituye un sistema completo de personalidad.

| Tipo | Responsabilidad |
|---|---|
| ExperienceEvent / MemoryKey / MemoryStrength | Resultado observado, acción/objetivo e intensidad normalizada. |
| ExperienceMemory | Caché compacta de asociaciones, capacidad fija, persistencia versión 1. |
| MemoryDecayPolicy | Decaimiento explícito según tiempo ecológico; política exponencial por defecto. |
| LearningRule / LearnedAssociation | Actualización acotada con observaciones adquiridas. |
| PersonalityProfile | Contenedor explícito de asociaciones aprendidas, vacío hasta recibirlas. |
| PsychologicalModifier / UtilityModifierProvider | Ajuste limitado y razón observable. |
| PsychologyExtension | Puente registrado mediante BiologyExtensions. |

Emitir eventos significativos después de una acción física: comida realmente pagada, daño o fracaso real de una ruta. Utilizar `organism.ecologicalTime()` para eventos y evaluación; no mezclarlo con edad u hora de mundo. El addon actual observa alimentación y fallos de vuelo en Shores. No registra frames, no escribe genes y no construye rasgos falsos.

Ejemplo de integración sin dependencia opcional:
```java
BiologyExtensions.event(id, new BiologyExtensions.Event("FEED", "", paidMass, now));
BiologyExtensions.save(id, organismTag);
BiologyExtensions.load(id, organismTag);
BiologyExtensions.inspect(id, now, inspectorJson);
```
Las llamadas sin proveedor activo no hacen nada. La suma de modificadores se recorta a ±0.15 después de gates; nunca hace válida una acción imposible. Al descargar, guardar y llamar remove(id). UI solo ofrece Psychology si el JSON recibido contiene datos adquiridos reales.
