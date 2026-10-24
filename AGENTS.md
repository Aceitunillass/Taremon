# Trabajo en Taremon

- Este repositorio contiene cinco módulos Gradle bajo `modules/`; conservar sus límites y dirección de dependencias.
- Leer `docs/audit/0.8.0-pre.1/followup-121/RESULTADOS.md` y `PENDIENTES.csv` antes de continuar la auditoría. Hay fallos de integración abiertos.
- Mantener la regla visual de un voxel del modelo por píxel/voxel de bloque; no reescalar globalmente modelos ni simplificar assets sin una petición expresa.
- No cambiar gameplay, genética, física, animaciones, aspecto visual ni formato de guardado para resolver tareas de organización o rendimiento. Las correcciones de comportamiento deben justificar su causa y contar con validación adecuada.
- No rebajar asserts ni desactivar pruebas para obtener un resultado verde. Distinguir errores de juego, fixtures defectuosos y resultados variables.
- No usar límites de población que eliminen organismos o biomasa para compensar rendimiento.
- Compilar con Java 21, Gradle 8.12 y `-PwithPsychology` para incluir los cinco módulos. Pasar la revisión real con `-PreleaseRevision`.
- Ejecutar las pruebas pertinentes. Informar por separado de las ejecutadas, las fallidas y las pendientes; no presentar los benchmarks como pruebas funcionales.
- No abrir ni modificar partidas del usuario sin una petición expresa. Usar mundos QA desechables.
- No subir cachés locales, credenciales, partidas ni nuevos outputs de compilación como cambios de código.
