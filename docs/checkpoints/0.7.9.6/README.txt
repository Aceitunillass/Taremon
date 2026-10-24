TAREMON SHORES — CHECKPOINT 0.7.9.6 (2026-10-22)
Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21

ESTADO
Checkpoint solicitado durante el desarrollo. No es el cierre de todos los reportes.
Compilación y architectureCheck: correctos. 18 pruebas JUnit, 0 fallos/errores/omitidos.
Auditoría estática: 6392 recursos, 1989 JSON, 635 referencias resueltas, sin errores.
No se ha iniciado el cliente. Los nuevos GameTests de movimiento/madriguera no han
terminado: se interrumpió su preparación para entregar este checkpoint. No se atribuyen
resultados ni FPS a esos tests. Los cambios de movimiento están incluidos y pendientes
de esa validación. El source conserva sus pruebas para continuar.

INCIDENTE HOTFIX5: HECHOS Y LÍMITES
Los logs registran retrasos del servidor de 231444 ms y 166825 ms. El guardado final
se prolonga más de dos minutos. No hay OutOfMemoryError ni informe de crash que
permita afirmar una causa única. Una presión de memoria/paginación es compatible
con el bloqueo de todo el equipo, pero no está demostrada sin perfil de memoria/GC.
El save contiene 507 entidades guardadas, no una explosión de millones de animales.
El archivo del ecosistema se expande de 10063777 a 173680571 bytes al leerlo.

CORRECCIONES INCLUIDAS
- Genética agregada: almacenamiento compacto versionado, sin pérdida de genes ni
  proporciones. Lectura compatible con el formato anterior y validación atómica.
- Caché por población para coincidencias genéticas durante mezclas; limitada a 128
  entradas, invalidada cuando cambia la composición de genomas. Hash genómico cacheado.
- Detección del suelo en coordenadas exactas; corrección de propulsión al no poder
  girar en corredores, y eliminación del impulso horizontal en rutas verticales.
- Mantis: no cancelar el acercamiento a la cámara al intentar poner huevos; soporte
  real local al poner. Capacidad de enterrarse en sedimento húmedo sin depender de
  que la telemetría de humedad ya esté disponible. Profundidad visual para cuerpo sin concha.
- Mejillón: reinicio de residencia/adhesión al perder el sustrato.
- Barnacles: bases oscuras 4x4x4 en familias pedunculadas, cierre de huecos, recorte
  de caras internas/parciales y corrección de orientación X de Bedrock/GeckoLib;
  placas juveniles con borde nativo y UV opaco; cirros sin plano central coincidente.
  Actualizados sus 26 sprites Discovery; otras 998 casillas conservadas byte a byte.

PRUEBAS DEL SAVE (lectura y escritura, sin simular el mundo)
31252 poblaciones / 282760 cohortes: genes, perfiles y proporciones coinciden con
la carga del hotfix5. La recarga del formato compacto mantiene todos los bits.
Genética NBT: 137870762 -> 9975436 bytes.
Asignaciones durante save() de genética: 366873720 -> 17371968 bytes (~95,3% menos).
Tiempo acumulado de save() en esta máquina: 109,041 -> 9,563 ms (microbenchmark,
no FPS ni tiempo de salida de Minecraft). El archivo completo convertido en copia:
173680571 -> 46097765 bytes sin comprimir; 10063777 -> 5731296 bytes gzip.
3000 mezclas/divisiones/reinicios comparados con el algoritmo publicado: resultados
bit a bit iguales. No se han eliminado organismos/biomasa ni cambiado multiplicadores
para obtener estas cifras. Esto corrige un coste real; no prueba por sí solo que todos
los bloqueos del cliente estén resueltos.

INSTALACIÓN
1. Haz una copia del mundo antes de probar este checkpoint.
2. Con Minecraft cerrado, sustituye las versiones anteriores de Taremon Shores y
   AnchorLib por las de mods/. No conserves dos versiones del mismo módulo.
3. GeckoLib 4.8.4 ya está incluido; conserva una sola copia. NeoForge no está incluido.
4. El formato de genética del save se migra al guardar. Para volver al hotfix5 utiliza
   la copia previa del mundo: el hotfix5 no entiende el nuevo formato compacto.
No se incluye ni se ha sobrescrito tu mundo personal.

MÓDULOS
Taremon Shores 0.7.9.6; AnchorLib Core 2.0.10; Biology 2.3.9;
Environment 2.0.10; Psychology 2.0.2; GeckoLib 4.8.4.

CONTINUACIÓN
Completar los GameTests nuevos de corredores, madriguera y residencia del mejillón;
validación en una copia del mundo con perfiles de CPU/GC y salida limpia; verificar
el incidente de 1 FPS en cliente. Mantener abiertos los demás reportes no documentados
como resueltos aquí. No se ha repetido la prueba anual.
