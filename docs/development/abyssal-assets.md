# Recursos abisales

`python3 tools/assets/abyssal.py` genera anatomía nativa, atlas y seis máscaras de emisión para hagfish y pepino abisales, adultos/juveniles y cadáveres. Completa después el paso `tools/assets/native_anatomy.py` para el tamaño definitivo del hagfish y ejecuta `tools/assets/carcass_detail.py` y termina con `tools/assets/remains_bounds.py`. El orden completo está en `workflow.md`. No requiere scripts de actualización históricos.

No hay escalado global. Cada dimensión no nula corresponde a píxeles enteros de 1/16 de bloque; los planos tienen un único quad que el material dibuja por ambas caras. El pepino contiene órganos opacos dentro de una piel translúcida.

`AbyssalGlowLayer` reutiliza la geometría animada y seis máscaras precalculadas. `AbyssalGlowRenderType` usa el shader `abyssal_glow`: sin sombreado difuso, ganancia de 2,5, intensidad completa hasta 12 bloques y desvanecimiento hasta 32 como mínimos del canal emisivo. Piel y mundo mantienen su niebla. El pase aditivo conserva LEQUAL y no escribe profundidad: las paredes lo ocultan. No crea iluminación de bloques ni texturas o partículas por frame.

El hagfish emite de forma habitual; el pepino sólo durante `AbyssalDefense`, con coste de reserva, duración, enfriamiento y persistencia. El reloj de animación respeta velocidad y pausa.

Ejecuta `TAREMON_MINECRAFT_CLIENT_JAR=/ruta/client-1.21.1.jar python3 tools/graphics/abyssal_glow_qa.py` para comprobar el shader final, oscuridad, distancias, máscaras y oclusión. Necesita Pillow, NumPy y EGL/OpenGL; no inicia el cliente de Minecraft.

Son diseños fantásticos de Taremon: la cresta tipo oarfish y las luces del hagfish no se presentan como anatomía real de los mixinos.
