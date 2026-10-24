# Baby sea snail — revisión de poses y texturas

Se corrige la desaparición de pupilas durante el descanso ordinario: BabyPose ocultaba el padre eyes y CreatureRenderer propagaba la ocultación a sus hijos pupil_left/pupil_right. Blink ya selecciona una textura de ojos cerrados; ocultar además los cubos de pupilas deja huecos. Ahora el caracol mantiene la geometría ocular en descanso y usa la textura de párpados existente. La retracción real dentro de refugio conserva la ocultación deliberada, así como las poses de otros morphs.

Inspección ejecutada de los assets locales de base: baby.animation.json no contiene clips; las poses juveniles se calculan en Java, no mediante ese JSON. turban_snail.png y turban_snail_closed.png son 128×128, difieren en dos píxeles RGBA y tienen idéntica alfa en todos los píxeles. No se editan texturas ni modelos.

Se actualiza la regresión de descanso para el nuevo contrato de párpados, manteniendo la comprobación de retracción, y se añade una prueba del canal alfa de ambos assets. Esas pruebas JUnit aún requieren ejecución con la toolchain completa. No se afirma una validación gráfica de cliente ni se da por resuelta la desaparición intermitente del cuerpo o su aparente propagación entre individuos. Queda pendiente reproducir esa parte con daño y varios individuos en el renderer real. El Kariba no fue modificado.
