# Revisión de FPS y ecología — estado de trabajo, 21 octubre 2026

Base recuperada: Taremon_0.7.9_HOTFIX1_SOURCE.zip, SHA256 003282524cc6780f9ba5fc2276a18e0e25b0b53b4c99e62ef339688154322a13.
Save original recuperado: El Kariba(6).rar. No se modifica.

No es una entrega ni un informe de problemas resueltos. Los reportes requieren reproducir la causa, probar la corrección y medir regresiones. La prueba anual permanece cerrada.

## Rendimiento
- CERRADO por el usuario: caída puntual a 8 FPS; no se sigue investigando ni se solicita otro perfil.
- Pendiente: lag al ascender desde el abismo (render, carga de geometría o CPU aún sin separar).
- Comparación anterior interrumpida por mantenimiento automático: no hay resultado A/B completo conservado. No inferir FPS de tiempos de servidor.

## Ejecución y locomoción compartidas
- Objetivos que no concluyen; hambre con comida disponible, sin acceso/pago efectivo.
- Animación de caminar/huir sin desplazamiento continuo en shrimp.
- Vuelo bloqueado ante sólidos y oscilación sobre oleaje.
- Gasterópodos intentando escalar desniveles de dos bloques.
- Hagfish: velocidad física frente a animación y preferencia de locomoción bentónica/subterránea.
- Propágulos y larvas llegan a destino adecuado pero no se establecen.
- Reef echinoderm en pared: pérdida de adherencia, caída y asfixia.
- Reef symbiont: desaparición al generar y falta de establecimiento de simbiosis.
- Sessiles/semisessiles: coexistencia física con macroalgas, sin falsas colisiones.

## Alimentación y fisiología
- Ballenas: inanición/hipoxia y muertes simultáneas reportadas; separar aire atmosférico, ascenso, acceso oral, crías dependientes y reservas.
- Gaviotas: comida viva cercana ignorada y agua dulce no utilizada.
- Manta rayas, sea slugs, sea cucumbers y hagfish abisales: supervivencia y alimentación efectiva.
- Prawn/crayfish seleccionan zonas abisales; sea slug sólo sobrevive profundo/caliente según reporte.
- Felicidad: pérdidas y recompensa por alimentación real.
- Sea snail: consumo de algas y frecuencia de bocados.
- Reservas orgánicas y alimentación oportunista: comprobar qué existe antes de añadir duplicados.
- Reproducción, detritos y abioticmass: balance de flujos reales; evitar multiplicadores para ocultar fallos de ejecución.

## Conchas, enterramiento, reproducción
- Sea snail: primer hallazgo en source, requisitos adultos 150 hambre/850 energía y demora 24.000 ticks, frente a ConstructionRules 500/300. Aún sin reproducción dinámica nueva.
- Bivalvos: concha incompleta, falta de enterramiento, mejillones sin búsqueda de sustrato e intersección con sólidos.
- Conchas enterradas expuestas en bordes de bloques: coherencia máscara/sustrato.
- Petición nueva: madrigueras de mantis 2–3 bloques más profundas; enterramiento de huevos shrimp, eclosión y emergencia segura. No se considera un arreglo ya existente.

## Biomasa y gráficos
- Macroalgas: iluminación de caras laterales e inferiores, rendimiento y coexistencia de soportes.
- Macroalgas: producción de biomasa y coste/visibilidad de propágulos.
- Barnacles: revisar geometría/fenotipos mostrados sin rediseños indiscriminados.
- Cirros de reef: color de simbionte, separar tintado de transparencia y ojos.
- Capturas vistas: 200517, 201934, 204444. Las imágenes documentan apariencia e intersecciones; no prueban causas de IA o balance.

## Validación pendiente
- HECHO: Java 21, Gradle y dependencias recuperados; hotfix.2 validado y entregado.
- Pruebas con mundo copiado, necesidades intermedias, rutas fallidas y pagos reales.
- Preservar voxel/pixel, recursos visuales no relacionados, guardados y arquitectura compartida.
- Compilar JARs nuevos sólo después de validación; no reenviar antiguos como arreglados.

## Continuación hotfix.3
Siete causas reproducidas y corregidas: aproximación sin waypoint, aire exterior, saliencia alimentaria de gaviota, pérdida por redondeo de bocados, simbiosis sana, luz de raíces de algas, colisión de códigos de animación coral/partículas. Ver RELEASE_HOTFIX3.md para alcance y evidencias. La batería ampliada mantiene catorce fallos anteriores que no deben ocultarse.
