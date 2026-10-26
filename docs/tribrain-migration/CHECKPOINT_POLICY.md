# Checkpoints frecuentes durante el cierre

Petición actual: completar migración y resolver fallos, con checkpoints más frecuentes.

Guardar cada bloque funcional en la rama antes de pruebas largas, identificado como
candidato no validado. Guardar los resultados y la revisión exacta al terminar el bloque
o una corrección focalizada. No acumular varios bloques nuevos sin respaldo de source.
Conservar evidencia cruda antes de ampliar la prueba o cambiar el código bajo prueba.

El source completo ya tiene una base y overlays verificables. Los próximos paquetes
serán deltas pequeños y evidencia/JAR independientes para evitar duplicar assets y
agotar la cuota. Cada recibo documentará bases, orden de aplicación, hashes y límites.
No borrar respaldos del usuario para liberar espacio. GitHub conserva código y recibos.

No mezclar aprobación de unitarios, pruebas focalizadas y suite completa. No cerrar
un fallo porque desaparezca de una ronda variable. Los contratos incompatibles y
las entradas externas ausentes deben resolverse explícitamente, sin rebajar asserts.
