# Taremon

Código de Taremon Shores y sus cuatro librerías, organizado como un proyecto Gradle con cinco módulos.

| Módulo | Carpeta | Función |
|---|---|---|
| Taremon Shores | [modules/taremon-shores](modules/taremon-shores) | Mod de simulación ecológica, fauna, flora, recursos, modelos e interfaces |
| AnchorLib | [modules/anchorlib](modules/anchorlib) | Núcleo común, reloj del Anchor y contratos compartidos |
| AnchorLib Environment | [modules/anchorlib-environment](modules/anchorlib-environment) | Ambiente, campos espaciales, clima, agua y render ambiental |
| AnchorLib Biology | [modules/anchorlib-biology](modules/anchorlib-biology) | Biología, genética y arquitectura común de decisiones |
| AnchorLib Psychology | [modules/anchorlib-psychology](modules/anchorlib-psychology) | Memoria, aprendizaje y conducta individual |

## Punto de partida

Importación del checkpoint **0.8.0-pre.1 AUDIT121**, revisión de origen `e3c836d2e9bf246cb07c1cf82aba944b98fc5592`.

La auditoría sigue abierta: la última ronda documentada tenía 566 de 609 GameTests superados, con 43 fallidos. Las 1.693 comprobaciones unitarias y gráficas de esa entrega pasaron. Estos son resultados del checkpoint original; no son una ejecución nueva en GitHub.

- [Resultados de auditoría](docs/audit/0.8.0-pre.1/followup-121/RESULTADOS.md)
- [Casos pendientes](docs/audit/0.8.0-pre.1/followup-121/PENDIENTES.csv)
- [Instrucciones originales del source](docs/repository/SOURCE_README.md)
- [Procedencia y comprobación de importación](docs/repository/IMPORT_VERIFICATION.json)

## Compilar los cinco módulos

Minecraft 1.21.1, NeoForge 21.1.249, Java 21 y Gradle 8.12.

Linux/macOS:

```bash
./gradlew --no-daemon -PwithPsychology -PreleaseRevision="$(git rev-parse HEAD)" build
```

Windows PowerShell:

```powershell
.\gradlew.bat --no-daemon -PwithPsychology "-PreleaseRevision=$(git rev-parse HEAD)" build
```

Los JAR se generan en `modules/<módulo>/build/libs/`. La acción manual **Compilar Taremon - JARs y pruebas** también permite compilarlos desde la pestaña Actions. Los tests de integración GameTest y los tests gráficos nativos tienen sus propios requisitos y tareas; consultar el informe antes de interpretar omisiones o fallos conocidos.

## Organización

Cada mod conserva su `build.gradle`, `src/main`, pruebas y recursos dentro de su carpeta. Los archivos Gradle de la raíz coordinan las dependencias entre módulos. La importación conserva los archivos del checkpoint y no modifica la partida El Kariba.
