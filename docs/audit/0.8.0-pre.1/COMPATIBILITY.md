# Compatibilidad y guardados

| Componente | Versión de esta entrega | Dependencias |
|---|---|---|
| Minecraft | 1.21.1 | Java 21 |
| NeoForge | 21.1.249 | Sin cambio de plataforma |
| GeckoLib | 4.8.4 | Externo; no incluido dentro de los cinco JAR |
| AnchorLib | 2.0.11 | Base común; correcciones de texto e índices |
| Environment | 2.0.11 | Core; correcciones de ciclo de vida GPU/red |
| Biology | 2.3.11 | Corrección de inicialización; mismas reglas genéticas |
| Psychology | 2.0.2 | Addon opcional; versión conservada, compilado y probado |
| Taremon Shores | 0.8.0-pre.1 | Conjunto anterior y GeckoLib |

Los IDs de registro, campos NBT, codecs, genoma, cohortes, huevos, identificadores y relaciones de hospedaje mantienen su esquema. La conversión histórica de claves de celda con bit alto ya existía; se mantiene expresamente en el loader, recuperando stocks una sola vez. El rechazo añadido afecta a las consultas vivas inválidas, no a las coordenadas firmadas legítimas ni a los índices de celdas válidas.

Las cuatro comparaciones deterministas de NBT celular coinciden exactamente. Hay pruebas de serialización/identidad y ciclos gráficos reales de guardado y recarga en una arena. Esto no prueba el estado de una partida arbitraria ni de todos los mods del perfil. «El Kariba» no se adjuntó en esta ejecución ni se modificó.

Esta prerelease conserva bloqueo de aceptación por integración ampliada. No sustituir la única copia de una partida. Usar el conjunto completo de cinco binarios, sin versiones duplicadas, y conservar los cinco anteriores para reversión. Psychology es opcional para jugar; estuvo habilitado en la validación conjunta.

La revisión declarada dentro de cada JAR corresponde al commit de código de RELEASE_REVISION; el source distribuido añade ese sello generado al árbol del commit. Los hashes finales permiten distinguir estos binarios de cualquier JAR anterior renombrado. El identificador histórico de procedencia de assets se conserva porque las imágenes, geometrías, sonidos y shaders no se editaron.
