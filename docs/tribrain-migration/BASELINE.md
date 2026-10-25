# CP00 — baseline de la migración tricerebro

Fecha: 2026-10-25, Europe/Madrid. Estado: NOT_VALIDATED (build nuevo en preparación).

- Repositorio: Aceitunillass/Taremon.
- HEAD de main observado: `6b8b5e1edc0b83c379a19cf1098916472872f1cd`.
- Árbol de partida: `4515dc3983c6c3a291490868873a42d0a874dd09`.
- Rama creada desde ese SHA: `work/tribrain-global-ai`; main no se modifica.
- Handoff documental consultado: `caa3d5bc0c73a96e0105574ed9d6e06f6f8b6961`.
- Última revisión binaria previamente documentada: `d7dacb8b05c3f00535274200b3cc94441509e956`.
- El experimento `reports2-candidate` queda excluido.

## Recuperación verificada

La clonación CLI falló por falta de autenticación; el conector GitHub funciona.
Se materializó el respaldo AUDIT121_SOURCE (libfile_476cc6fa44848191bc0820d87db6dda1).
10.933 blobs coincidían con HEAD; otros 100 se recuperaron de GitHub fijando la revisión.
Cinco archivos requirieron fetch_blob para conservar CRLF o ausencia de salto final.
Resultado: **11.033/11.033 blobs**, verificados con SHA1 Git `blob <longitud>\0<bytes>`.
El árbol recursivo de GitHub contiene 11.597 entradas y `truncated=false`.
La copia reconstruida es un árbol de source, no una clonación con historial Git.
No se recuperaron ni abrieron mundos del usuario. Los outputs y herramientas están fuera del source.

## Módulos y dependencias

| Módulo | Versión de partida | Responsabilidad |
|---|---|---|
| anchorlib | 2.0.11 | Identidad, reloj, selección Utility compartida |
| anchorlib-environment | 2.0.11 | Entorno y campos físicos |
| anchorlib-biology | 2.3.11 | Genética, decisiones, ejecución, fisiología |
| anchorlib-psychology | 2.0.2 | Extensión de memoria y aprendizaje |
| taremon-shores | 0.8.0-pre.1 | Organismos, efectores y simulación |

Conservar las restricciones de `architectureCheck`: Core no importa Environment/Biology/Psychology/Shores;
Environment no importa Biology/Psychology/Shores; Biology no importa Psychology/Shores; Psychology no importa Shores.
Minecraft 1.21.1, NeoForge 21.1.249, Java 21, Gradle 8.12. Psychology incluido con `-PwithPsychology`.

## Evidencia histórica, no reejecución

REPORTS2 documenta 1693 tests normales y 36 EGL correctos, y 7 GameTests seleccionados de 617 registrados.
La ronda AUDIT121 anterior documenta 566/609 aprobados y 43 registros fallidos. No se dan por cerrados.
El CSV incluye nombres repetidos y casos de fixture/contrato; 43 registros no significa 43 bugs distintos confirmados.
Ni estos resultados ni las cifras históricas de rendimiento se presentan como validación de esta sesión.

## Preparación actual

Java inicial 17; descargados OpenJDK 21.0.2 y Gradle 8.12 fuera del repo.
Primer build detenido al resolver ModDev 2.0.148, antes de compilar fuentes.
Se investiga proxy/certificados Java del entorno; no se cambia la versión del plugin para eludir el problema.
Comando previsto:

```sh
gradle --no-daemon -PwithPsychology -PreleaseRevision=6b8b5e1edc0b83c379a19cf1098916472872f1cd build :taremon-shores:nativeGraphicsTest :anchorlib-environment:nativeGraphicsTest
```

Antes de CP02: completar auditoría de rutas, cobertura y baseline; registrar cualquier bloqueo sin alterar tests.
