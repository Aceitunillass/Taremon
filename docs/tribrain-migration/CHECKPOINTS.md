# Checkpoints

## CP00a — source y rama recuperados

Estado: NOT_VALIDATED. Source de main `6b8b5e1` verificado: 11.033 blobs idénticos.
Este commit solo añade documentación de recuperación; no implementa IA ni cambia reglas de juego.
La revisión de este checkpoint es el commit que introduce esta sección, visible en el historial de la rama.
El build nuevo todavía no está validado. Ver BASELINE.md y STATUS.json.
Siguiente acción: resolver la preparación de Gradle; completar CP00 y auditar CP01 antes de implementar contratos.

Los siguientes checkpoints deben registrar resultados reales, SHA previo y archivos afectados.
No declarar CP01 completo solo por generar un catálogo estático: faltan pruebas dinámicas y trazado de ejecución.

## CP01a — inventario estático y hallazgos iniciales

Estado PARTIAL / NOT_VALIDATED. Predecesor a0a8a285024c49eb9dfaf2c0897ce1a63a3e2926.
44 Morph, 5 representaciones auxiliares, 33 coincidencias de entradas. Ocho hallazgos
estructurales documentados con pruebas propuestas; no ocho bugs jugables reproducidos.
Sin cambios de producción. Build sin validar, cero tests nuevos ejecutados.
El entorno temporal se reinició: toolchain y logs locales anteriores perdidos.
El ZIP CP00 se volvió a descargar y pasó SHA256, CRC y hash de los 11033 blobs.
La última salida observada del build indicaba fallo durante preparación; la causa detallada
no se recuperó. Debe repetirse, sin atribuir el fallo al código ni afirmar que es solo red.
Próxima acción: nueva preparación reproducible y completar auditoría dinámica antes de CP02.

## CP00b / CP01b — baseline recompilado y auditoría ampliada

Predecesor edc709048aa3346376087b2ff71a1ec80df6afc6. Build de cinco módulos correcto:
1693 normales +36 EGL, cero fallos, todas las 36 tareas ejecutadas, salida 0.
Los dos fallos previos de NeoForm se explican por ProcessHandle.command vacío;
adaptación exclusiva del arranque local, sin cambios de código de los mods.
Auditoría: diez hallazgos estructurales, escena/daño/barnacles trazados; contratos objetivo
y memoria saliente documentados. CP01 sigue en curso por cobertura dinámica e integración.
Siguiente acción: pruebas del registro real y perfiles inmutables; GameTests/guardados pendientes.

## CP02a candidato — primer contrato de perfiles

Predecesor ae0083036bca0fee1a6256286aad5fe2cc21882d. Estado NOT_VALIDATED_CANDIDATE.
Añadidos BrainProfile inmutable y BrainProfiles con 44 presets explícitos .50 PROVISIONAL.
Cinco pruebas nuevas: curva, dominio inválido, presets de tipos reales, tipo desconocido
y registro real contra AI_COVERAGE. No cambia aún ningún selector ni NBT de organismos.
CP01 continúa pendiente en sus comprobaciones dinámicas de etapas/efectos e integración;
se permite este contrato aditivo aislado porque no modifica decisiones ni efectos del juego.
CP02 completo requiere aún contexto, señales de emergencia, árbitro y estados de ejecución.
El baseline está resguardado en libfile_9afb9883facc819195cf1f382c7dac41.
