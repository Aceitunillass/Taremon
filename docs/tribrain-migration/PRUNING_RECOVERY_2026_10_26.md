# Conservación tras mantenimiento del entorno — 26 octubre2026

El mantenimiento automático eliminó la copia de trabajo y los registros temporales
antes del último commit. No fue una eliminación del usuario. Base conservada en GitHub:
518ca281db8ef83f601669308bb18fa6641ae42a, tree eb9549f20fdda6ecaac0a188bdf81088c5025e8e.

## Evidencia recuperable

- CP03b completo: libfile_4a4478666e8c8191adfa3c828f4683e9,
  Taremon_Tribrain_CP03b_Source_Jars_Evidence.zip;179156751 bytes;
  SHA256 d3f80c9f3e92d8cab414a4ec69fcad32fb6777f12f9e724d32da3d135bd3c151.
- CP03c build: libfile_d37715833d308191be1aa59f107a5a1e,
  Taremon_Tribrain_CP03c_Build_Evidence.zip;33255497 bytes;
  SHA256 a2032685b62f0e5578df8dcd22892a723008665b1028f8bf6bb7ffec65a83e35.
  Incluye cinco JAR518ca28, XML1778 normales y23/24 focalizados; gráficos36 en0b3d96c.

## Observaciones cuyos registros crudos se perdieron

La primera suite518ca28 terminó582/623,41 fallos. Diez nombres diferían de CP03b:
actualsafegroomispaidboundedandthreatinterruptible,
camouflageutilityactualfoodcreditandreload,
emergedanimalsfallontodrygroundthroughordinaryticks,
everynewanimalescapesarealattackinsideanchor,
foragerfishactuallymovesafterattackinrunninganchor,
manualspawnoutsideanchorcanreacttorealdamage,nativelightcollisionandwater,
poorhabitatdoesnotprohibitfinitefoodforahungrybenthicanimal,
prawnexploreswithordinarynavigation,restingmedusadriftsforfreethenpaystoresist.

Controles CP03b:9/10 de esos nombres correctos; falló gravedad al emerger. El acicalamiento
falló en otro control aislado. Una ronda posterior del candidato dio33/36: fallaron
DeepHagfish, navegación de Prawn y reacción manual fuera del Anchor; los tres nuevos
casos y las comprobaciones de daño, comida local, camuflaje y medusa pasaron.
Son observaciones del transcript, no logs adjuntos ni prueba de ausencia de regresiones.
No usar estos recuentos como validación del código reconstruido.

## Ajustes reconstruidos, pendientes de nueva validación

Se reconstruyen de los parches del transcript: daños reales de MetabolicBody y cnidarios,
metadato opcional ContactDamageUntil independiente de la animación, viabilidad de SAFE
con protección real o dirección conocida, y valoración instintiva de urgencias atendibles.
Para URGENT: I=(alivia?1:valor_base)*producto(1-riesgo de urgencias sin aliviar).
D y S mantienen sus valores y pesos; la urgencia no obtiene prioridad crítica.
FORAGE sólo cuenta como comida en contacto local, usando LifeGoalRisk.nutritionCandidate.
Se reconstruyen también dos tests normales y un GameTest adicional, además de la búsqueda
de una superficie real en el fixture nuevo de ballena. Fixtures históricos sin cambios.

La revisión requiere repetir los cinco módulos, las1780 pruebas normales esperadas
y624 GameTests. No afirmar esos resultados antes de ejecutarlos. La migración universal
sigue incompleta:33 rutas individuales conectadas no cubren todos los estados/controladores,
agregados, simbiontes, algas/corales ni representaciones auxiliares. main no se modifica.
