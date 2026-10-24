# Seguimiento de 43 casos — checkpoint 24 octubre 2026

Auditoría abierta. No se certifican los 43 casos ni el parpadeo del baby sea snail.

## Producción

AnimalReproductionController liberaba incorrectamente un cortejo: al perder reservas retornaba antes de cancelar los enlaces recíprocos. La cancelación pasa ahora por el mismo controlador de cortejo, conservando gestaciones pagadas y la pareja elegida frente a pretendientes externos. Se añade una regresión para todos los ShoreMorph.

## Fixtures

- Ejecutar tickTransitions antes de medir recuperación en refugio y finalización del enterramiento, igual que el ciclo real.
- Enterramiento: comprobar profundidad >= .95 y pose real de filtración enterrada, además de persistencia.
- Pausar antes de editar arena/agua/aire y preparar el Anchor antes de reanudar: las escrituras sobre un Anchor activo son rechazadas deliberadamente.
- Medir caída del cnidario exterior en los chunks ya actualizados del GameTest, fuera de un Anchor pequeño; comprobar al menos 20 actualizaciones reales, manteniendo el plazo de 80 ticks.
- Separar conversión de concha y reproducción de esponja: durante conversión podía nacer una cría antes del balance inicial; no era biomasa creada en el tick medido.
- La prueba de ruta cnidaria comprueba cancelación y ausencia de swim/drift sin exigir a barnacles un clip idle ajeno a su modelo.

No se cambian assets, genética, formato de partidas, constantes de física ni multiplicadores globales.

## Ejecuciones observadas antes del reinicio del entorno

Ronda focalizada final: 7/7 superados: reserveLossReleasesReciprocalUnpaidCourtsAcrossMorphs, gastropodContactFertilizationPaysAndPersistsClutch, gullCourtDeadlineAndPoorHabitatPregnancyReachPersistentNest, unpaidCourtEndsAtDeadlineAndPaidCourtEndsForBothParents, unattachedCnidarianOutsideAnchorStillFallsInAir, losingSuitorCannotCancelAcceptedGestator, buriedStatePersistsBeyondBurrowClip.

Ronda anterior: también superados cnidarianRestAndBlockedRoutesClearTargetsAndSwimmingPose, exhaustedHermitRestsAndRecoversInsteadOfIdling, livingShellReproductionPaysRealReserveAndSurvivesReload, initiatedBurrowingFinishesAndShelllessClamRemainsBuried.

El entorno de ejecución se reinició durante el seguimiento y se perdieron los logs temporales y la toolchain. Estos resultados son observaciones de la sesión, no logs archivados de una entrega binaria. Se reconstruyeron los cambios sobre el commit GitHub 73ec84e7b0ee2e84ee344d70c7cbaa9cf91ae8ea. Hace falta repetir build, suite completa y GPU, y adjuntar sus XML/logs antes de entregar JARs de esta revisión. No se presenta ninguna compilación anterior como si incluyera estos cambios.

## Baby sea snail

La captura y los logs del usuario del 24 de octubre confirman que el problema continúa en su instalación. No hay excepción gráfica en los fragmentos examinados. El warning local_sun_core corresponde al mipmap de la textura del sol, los warnings de SoundEngine a audio y el aviso de versiones al historial del mundo. El aviso Sampler2 del shader emissive no basta para atribuirle el fallo: CreatureRenderer usa entityCutoutNoCull para anatomía y CreatureTranslucency (rendertype_entity_translucent) para piel juvenil. Debe reproducirse el renderer real con daño, varios individuos, poses y dos pasadas; las pruebas sintéticas existentes de capas y reset de huesos no demuestran que el fallo del usuario esté resuelto. El Kariba no fue abierto ni modificado.
