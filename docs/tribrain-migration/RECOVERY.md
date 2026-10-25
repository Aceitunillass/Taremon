# Recuperación

1. Consultar la rama `work/tribrain-global-ai` en GitHub y leer STATUS.json y CHECKPOINTS.md.
2. Con Git autenticado: clonar esa rama; comprobar `git rev-parse HEAD` y `git status --short`.
3. Sin autenticación CLI: conector GitHub para refs/trees/blobs. Verificar cada blob y conservar bytes exactos.
4. Leer AGENTS.md, BASELINE.md y docs/audit/0.8.0-pre.1/followup-121/{RESULTADOS.md,PENDIENTES.csv}.
5. Compilar los cinco módulos con Java21/Gradle8.12 y revisión real. Las correcciones del proxy pertenecen al entorno, no a los mods.
6. Completar AI_COVERAGE.csv y AI_AUDIT.md antes de cambios de producción. Incluir agregados, estados larvarios, coral y controladores alternativos; distinguir fisiología de selección.
7. No fusionar reports2-candidate, no escribir en main ni abrir El Kariba.

Entorno de esta sesión: /workspace/scratch/60f89b4d11d7/Taremon (source reconstruido sin historial).
Toolchain y logs están en ../tooling y ../logs. No son requisitos portables ni deben subirse como código.
Si se pierde scratch, GitHub conserva todos los blobs de partida y los checkpoints documentales.
El recibo de respaldo adicional se añadirá solo tras confirmación de guardado.

## Respaldo CP00 comprobado tras reinicio

Taremon_Tribrain_CP00_Source.zip: libfile_4e2af782943081918aa6cf1c2de7c9bc.
144782225 bytes; SHA256 53151dcaf05b40fa33e805cebac91486fba2ab4f1c6937a4f51d7b1bd62e6efb.
Re-descargado: CRC correcto y 11033 blobs del baseline idénticos. Incluye docs CP00,
no los nuevos documentos CP01: obtener estos de la rama de trabajo.
Toolchain y logs previos ya no están disponibles; no interpretar sus rutas como archivos existentes.

Baseline recompilado: checkpoint ae0083036bca0fee1a6256286aad5fe2cc21882d.
Evidencia: libfile_9afb9883facc819195cf1f382c7dac41, Taremon_Tribrain_CP00b_Baseline.zip,
33222509 bytes, SHA256 330846ea69c2cead8d2694df635fc4f57e9adc0e63fee60274dbf644d2518f4b.
Incluye cinco JAR de baseline, XML, logs, manifiestos y soporte de build local;
los JAR no contienen ese soporte. El source sigue en GitHub y el ZIP CP00.
