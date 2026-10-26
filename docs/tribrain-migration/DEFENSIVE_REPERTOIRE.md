# Respuestas físicas al daño — candidato pendiente

La suite624 de17ebd00 detecta BURROW_ENTER excluido expresamente por el árbitro
porque el informe de daño de MetabolicBody sólo admite FLEE. El candidato amplía
el vocabulario a las defensas ya existentes de esa familia: FLEE, BURROW_ENTER,
REFUGE, REFUGE_HOLD, TAIL_DEFEND y THREAT_SLIME. Los proveedores y preflight conservan
sus gates de sustrato, cercanía, recursos, anatomía y cooldown; no se añaden actos ni
se obliga a escoger un nombre de especie. No se cambia masa, coste o daño.

El test nuevo deja de exigir exclusivamente FLEE y comprueba que admite enterramiento
y excluye alimentación: un impacto no debe borrar una defensa física válida.
Los tests históricos no cambian. Si el árbitro escoge otra defensa permitida, debe
registrarse y contrastarse el resultado, sin forzar un score para obtener verde.

Suite17ebd00 en curso, con código anterior a este ajuste. Los1780 normales archivados
corresponden a17ebd00. Este candidato está NOT_VALIDATED hasta compilar y probarlo.
También se observa que un hagfish enterrado elige comida local autorizada frente
a EMERGE cuando hay ambas opciones; la diferencia sigue abierta y requiere contrastar
reglas canónicas y efectos físicos, sin alterar el assert histórico.
