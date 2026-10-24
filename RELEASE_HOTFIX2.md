# Taremon Shores 0.7.9-hotfix.2 — correcciones verificadas y pendientes

21 de octubre de 2026. Build: `0.7.9-HOTFIX2-20261021`.

Esta entrega corrige tres problemas concretos. **No certifica que los FPS hayan vuelto de 8 a 40, ni que esté resuelta la lista completa de alimentación, movimiento y balance.**

## Cambios

1. **Construcción de conchas:** los gasterópodos adultos constructores usan `ConstructionRules`, como los demás constructores. Se retiran el requisito particular del sea snail de hambre ≤150/energía ≥850 y la demora de 24.000 ticks para comenzar. Deben seguir teniendo hambre <500, energía ≥300, ausencia de amenaza y minerales locales reales. Los requisitos propios de las crías y la geometría/textura de conchas permanecen. Una prueba ejecuta necesidades reales en sea snail y murex con hambre 300/energía 600 y comprueba crecimiento y gasto; otra comprueba que hambre o falta de minerales impiden construir.
2. **Falsa asfixia junto a soportes:** `ArticulatedBody`, `MetabolicBody` y `FlightBody` delegan en la comprobación física común de `BodyClearance`. El hagfish conserva su permiso de sustrato granular durante enterramiento. La prueba de reef bajo un bloque fallaba antes aunque su cuerpo no colisionaba; pasa después en las seis caras. La prueba existente sigue detectando un bloque que realmente ocupa el cuerpo del hagfish. La forma de colisión y las reglas de adherencia no se rediseñan.
3. **Trabajo redundante en frondas opacas:** se elimina su estado de ordenación por distancia y el reenvío de índices al cambiar de cámara. La ordenación se conserva en el resto de materiales. No se reducen los FPS de animación, la densidad ni la geometría. La comprobación de asfixia crea la forma voxel sólo cuando encuentra un bloque sofocante, evitando ese gasto en agua/aire libres.

También se actualiza una prueba antigua que intentaba invocar `separation(int)` cuando la firma real es `separation(double)`; no se cambia el resultado esperado ni la locomoción para hacerla pasar.

## Validación ejecutada

- Compilación Java 21 / NeoForge 21.1.249.
- 53 GameTests de Minecraft, todos aprobados. Incluyen colisiones, enterramiento, separación de organismos ocultos, seis caras de soporte del reef, supervivencia, gravedad de conchas, pausa/interpolación, alimentación de ballenas/hagfish y recuperación de movimientos. Son escenarios controlados; no equivalen a observar todo El Kariba.
- Cinco pruebas unitarias/gráficas aprobadas, sin omisiones: dos de interpolación de propágulos, dos de construcción y una gráfica nativa.
- La prueba gráfica ejecuta el shader y las clases de subida/dibujo de Minecraft en EGL/llvmpipe. Compara hotfix.1 con el render actual usando 128 algas con el atlas real y un propágulo móvil. **Los píxeles del framebuffer coinciden exactamente en los 60 fotogramas comparados**, con cámara desplazándose. No se usó un cliente interactivo ni la GPU del jugador.
- No se cambian archivos de modelos, texturas, animaciones o sprites. Se conservan los JARs de AnchorLib de la entrega anterior porque no se modificó su código.

## Medida de rendimiento limitada

En los 40 fotogramas registrados después del calentamiento de esa escena, la mediana del trabajo CPU de actualización fue 1,249 ms en el control y 1,097 ms en el actual; la mediana de asignaciones, 718.656 frente a 710.032 bytes. Son datos exploratorios de una ejecución, con control antes del candidato y render por software: no demuestran una mejora equivalente en una partida, ni explican por sí solos una caída de 40 a 8 FPS. El CSV conserva también tiempos GPU, sin atribuirles una mejora independiente porque el orden de ejecución y el driver pueden sesgarlos.

La comparación anterior del servidor 0.7.9/hotfix.1 quedó interrumpida por mantenimiento automático del entorno. No se presenta como una comparación terminada. La prueba anual permanece cerrada por instrucción del usuario.

## Pendiente: no afirmar que está arreglado

La relación detallada está en `docs/validation/hotfix2/ISSUES.md`: alimentación/hidratación de gaviotas, ballenas y demás fauna; muertes simultáneas; navegación bloqueada y velocidad efectiva; preferencias de profundidad; establecimiento de propágulos; enterramiento y madrigueras de shrimp/huevos; balance de reservas, reproducción y reciclaje; coexistencia con algas; iluminación lateral/inferior; forma de barnacles y tintado de cirros.

La fusión de reef symbionts libres dentro de una celda ya conserva masa y cohortes; no se ha eliminado esa agregación. No se ha demostrado que explique cada desaparición reportada ni se ha resuelto la selección de simbiosis.

Para localizar el cuello de botella de los 8 FPS hace falta un perfil del cliente afectado: F3+L, unos 10 segundos en la zona problemática, y el ZIP de `debug/profiling`. Un save actualizado con los animales en los estados descritos permitirá reproducir esos fallos concretos; el último recuperado aquí es El Kariba(6), anterior a estas nuevas observaciones.

## Instalación

Con Minecraft cerrado, sustituir el JAR anterior de Taremon Shores por `TAREMON_SHORES_PRERELEASE_0_7_9_HOTFIX_2.jar`. El ZIP de instalación incluye el conjunto completo compatible. Mantener una sola versión de cada mod. No se incluyen clases de pruebas ni instrumentación del entorno de compilación en los JARs de juego.
