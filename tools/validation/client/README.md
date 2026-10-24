# Pruebas del cliente

## Inspector y Field Clock 0.6.2

Usar exclusivamente una COPIA del save en `saves/KaribaCopy/`. El controlador modifica cámara, inventario y posición del jugador y crea una esponja de prueba en esa copia. No se incluye en los JAR instalables.

```sh
./gradlew -PwithPsychology -PgameTests -I tools/validation/client/observe062.gradle -PauditClientDirectory=/ruta/temporal :taremon-shores:runClient
```

La secuencia abre composición circular, barras, filtro, ficha individual y una ventana estrecha; prueba el evento de clic izquierdo del reloj y el uso derecho a 160 bloques, registra el modelo horario y captura ocho pantallas. La secuencia base termina después de 1.550 ticks de cliente con el jugador cargado; espera hasta 240 ticks adicionales en cada una de dos transiciones asíncronas. Debe aparecer `INSPECTOR_QA_COMPLETE`. Inspeccionar las capturas y el registro: un proceso que termina no acredita por sí solo una interfaz correcta.

La ejecución de aceptación usa OpenGL por software, 1.280×800 y límite de 30 FPS. No representa el rendimiento del ordenador del usuario. El pasado climático solo existe cuando se han registrado muestras reales.

## Validación anterior

# Prueba del cliente 0.6.1

Usar una COPIA extraída del save, nunca el original. El directorio de ejecución debe contener `saves/KaribaCopy/`. Se cambia la cámara y el modo del jugador de esa copia; Minecraft guarda al terminar. El controlador no se incluye en main ni en los JAR instalables.

Con Java 21 y un entorno gráfico disponible:

```sh
./gradlew -PwithPsychology -PgameTests -I tools/validation/client/observe.gradle -PauditClientDirectory=/ruta/a/ejecucion-temporal :taremon-shores:runClient
```

La prueba dura 1.900 ticks de cliente después de cargar el jugador. Captura cuatro vistas y cinco estados del overlay, busca dos posiciones físicamente sumergidas en la zona local del Anchor y recarga recursos. Abre el Anchor, selecciona temperatura, abre y cierra una ficha animal y cambia el inspector entre ambas manos y fuera de la mano. Registra selección, cabecera, visibilidad y caras del overlay. Crea una chonky de prueba exclusivamente en la copia del mundo. Los escaneos y el desplazamiento de cámara pertenecen exclusivamente al controlador de pruebas. Registra errores OpenGL, páginas de geometría, acciones y desplazamiento muestreado de la fauna. Una distancia recorrida puede incluir corriente: no prueba por sí sola que se haya completado un objetivo.

Los FPS dependen del entorno de ejecución. Esta aceptación usa OpenGL por software (llvmpipe), límite de 30 FPS, 1.280×800 y distancia 5; no predice los FPS del ordenador del usuario. Un dispositivo OpenAL nulo permite validar la carga de audio sin salida física, pero no valorar auditivamente sonidos.

GridQueryProbe es un microbenchmark Java de consultas cercanas, consultas lejanas y asignación al repetir el ámbito de memoria. Compilar con el classpath emitido por `:taremon-shores:writeValidationClasspath`, añadir su directorio de clases al classpath y ejecutar `GridQueryProbe` sobre las bibliotecas de cada versión por separado. No mide el cliente ni un tick completo.
