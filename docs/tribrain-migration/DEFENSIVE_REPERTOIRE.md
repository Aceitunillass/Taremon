# Respuestas físicas al daño: comprobación focalizada

Código f3354595f75e812773abe154645141a13cbece5c. El informe de daño de
MetabolicBody conserva todas las defensas existentes: FLEE, BURROW_ENTER, REFUGE,
REFUGE_HOLD, TAIL_DEFEND y THREAT_SLIME. Proveedores y preflight siguen validando
sustrato, cercanía, recursos, anatomía y cooldown. No cambian costes ni fisiología.

Los cinco módulos compilan;1780 normales aprobados,1570 ejecutados y210 reutilizados.
Los dos casos históricos de enterramiento defensivo vuelven a pasar: emergencia
sin caché ambiental y ataque con ticks reales hasta completar el enterramiento.
Las tres pruebas nuevas CP03c pasan:33 registros reales, aire de ballena y golpe real.
Focalizados5/6, Gradle1. Los asserts históricos no se cambian.

Sigue fallando aBuriedHagfishCanEmergeForKnownLiveFoodAsWellAsCarrion.
EMERGE está permitido; FORAGE local disponible obtiene mayor valor negociado.
La alimentación enterrada no está prohibida en el motor original: su efecto físico
requiere un control nuevo. El fallo no se declara resuelto ni se alteran puntuaciones
para forzar un nombre de especie. THREAT_SLIME paga recursos y vuelve a decidir con
su cooldown vigente; su inclusión no impide el enterramiento en los casos probados.

La suite completa anterior17ebd00 terminó587/624,37 fallos, incluidos cinco nombres
que no fallaron en CP03b. El mismo total no implica los mismos fallos. No se ha
repetido aún la completa en f335459. CP03 y la migración universal siguen incompletos.

Se añaden dos controles físicos nuevos, aún NOT_VALIDATED, para separar consumo
local realmente pagado de emergencia/salida y probar salida sin alimento local.
El caso histórico y el código de producción f335459 permanecen intactos.

Los dos controles físicos pasan en58fab902: FORAGE paga detrito real, reduce
hambre y aumenta reserva sin salir; al vaciar el alimento local EMERGE se ejecuta
hasta completar la salida. El caso histórico vuelve a fallar en esa misma ronda.
Su genética aleatoria se mantiene intacta. Los dos controles nuevos se fijan ahora
al genoma baseline para aislar disponibilidad de comida de umbrales heredados;
se repiten sin modificar asserts ni tasas. Hasta esa repetición, registrar ambas
versiones de fixture por separado.

Repetición determinista b027e7a finalizada:2/2, Gradle0. Ambos controles físicos
se mantienen con el genoma de referencia. Esto documenta el efecto permitido del
arbitraje, no convierte en aprobado el caso histórico que exige EMERGE pese a
existir comida local. CURRENT_GAME_TEST_* apunta a la última completa17ebd00;
CP03B_GAME_TEST_* conserva el baseline. Memoria saliente y rutas alternativas pendientes.
