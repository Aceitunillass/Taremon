# Seguimiento de los 121 GameTests fallidos

Base: source entregado `Taremon_0.8.0-pre.1_SOURCE.zip`, revisión declarada
`191d8c6b4f6cda356a0770453d4e19620462a247`. Se conserva como snapshot inicial
independiente; no se ha sustituido por el source OPT original.

## Correcciones de producción

1. `ArticulatedBody.isInWater`: la comprobación de fluidos vanilla anulaba el
   contacto de agua de marea que ya había reconocido el mixin común. Se usa la
   comprobación física común `OrganismPhysics.inWater`; se mantiene el requisito
   de contacto de `super.isInWater` y no se modifica ninguna dimensión ni constante.
2. Gestación articulada: las escenas coordinadas impedían avanzar una gestación
   ya pagada. El avance se separa de la ejecución de acciones. Pausa, delta y la
   exclusión del transporte por gaviota conservan sus condiciones anteriores.
3. Percepción: el tamaño de un progenitor reconocido ya no genera por sí solo
   miedo basal en su cría. La memoria de daño y los demás factores de amenaza
   siguen aplicándose. Nueva regresión: ausencia de miedo por tamaño y
   conservación del miedo aprendido ante un progenitor dañino.

No se han modificado assets, geometrías, animaciones, genomas, umbrales de
alimentación, costes metabólicos, balance de población ni formato de guardado.
No se ha abierto ni modificado El Kariba.

## Correcciones del entorno de pruebas

- Preparación efectiva de terreno y óptica antes de medir tiempo del Anchor.
  El helper solo prepara: no adelanta relojes ni crea reservas.
- Secuencia Pause/Edit/Resume para cambios de terreno que el juego prohíbe durante
  la simulación. Los asserts de consecuencias siguen presentes.
- Aislamiento opcional de casos en mundos QA desechables, preservando funciones,
  plazos, asserts y callbacks. Al terminar cada caso se limpian sus entidades,
  Anchors y chunks forzados. Esta clase nunca se empaqueta en JAR instalable.
- Presas realmente compatibles con el tamaño máximo existente de la gaviota;
  el movimiento impuesto de la presa usa el mismo delta de simulación que el ave.
- Gestantes separadas por paredes físicas para evitar depredación entre sujetos.
- Las comprobaciones de entrega parental esperan el contacto de la escena real;
  antes daban por instantánea una operación coordinada de varios ticks.
- Expectativas de saciedad, materiales registrados, pestaña creativa y geometría
  del espiráculo contrastadas con los contratos ya existentes. Se conservan las
  comprobaciones de masa, unicidad, guardado y efectos reales.

## Evidencia y límites

La ejecución original exhaustiva tenía 607 casos: 486 superados y 121 fallidos.
Los recuentos de rondas exploratorias anteriores al reinicio del entorno se
consideran históricos; sus logs temporales no están disponibles después del
reinicio. No se usan como validación de los binarios reconstruidos. Los logs
originales de la entrega sí se recuperaron desde su paquete de validación.

Se volverán a ejecutar las pruebas del source recuperado y se añadirá su resultado
concreto. Acelerar el servidor QA a 100 TPS reduce la espera de pruebas semánticas:
no constituye un benchmark de rendimiento de juego a 20 TPS.

Casos que no se cerrarán cambiando el juego para satisfacer un test antiguo:
- test que exige un save externo no adjunto;
- diferencias de intensidad halite/gypsum no definidas por los recursos actuales;
- expectativas de muerte en segundos frente a exposición expresada en días;
- expectativas de operaciones instantáneas que ahora ejecutan escenas;
- afirmaciones de equilibrio, navegación o rendimiento que sigan sin reproducirse
  de forma estable en un escenario controlado.

Estado de auditoría: ABIERTO, pendiente de la repetición documentada.
