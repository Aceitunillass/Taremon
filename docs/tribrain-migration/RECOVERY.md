> Current recovery pointer (2026-10-28): read RECOVERY_CURRENT.md and STATUS.json first. Source checkpoint 77083d2b6ea3e3b1a839202af77843ad34ab5027; exact run 40780031679. Historical instructions and counts below retain their original scope. Migration is not complete.

# Recuperación

1. Consultar la rama `work/tribrain-global-ai` en GitHub y leer STATUS.json y CHECKPOINTS.md.
2. Con Git autenticado: clonar esa rama; comprobar `git rev-parse HEAD` y `git status --short`.
3. Sin autenticación CLI: conector GitHub para refs/trees/blobs. Verificar cada blob y conservar bytes exactos.
4. Leer AGENTS.md, BASELINE.md y docs/audit/0.8.0-pre.1/followup-121/{RESULTADOS.md,PENDIENTES.csv}.
5. Compilar los cinco módulos con Java21/Gradle8.12 y revisión real. Las correcciones del proxy pertenecen al entorno, no a los mods.
6. Completar AI_COVERAGE.csv y AI_AUDIT.md antes de cambios de producción. Incluir agregados, estados larvarios, coral y controladores alternativos; distinguir fisiología de selección.
7. No fusionar reports2-candidate, no escribir en main ni abrir El Kariba.

Entorno de esta sesión: /workspace/scratch/60f89b4d11d7/Taremon (source reconstruido sin historial).
Toolchain y logs están en ../tooling y ../logs. No son requisitos portables ni deben subirse como código.
Si se pierde scratch, GitHub conserva todos los blobs de partida y los checkpoints documentales.
El recibo de respaldo adicional se añadirá solo tras confirmación de guardado.

## Respaldo CP00 comprobado tras reinicio

Taremon_Tribrain_CP00_Source.zip: libfile_4e2af782943081918aa6cf1c2de7c9bc.
144782225 bytes; SHA256 53151dcaf05b40fa33e805cebac91486fba2ab4f1c6937a4f51d7b1bd62e6efb.
Re-descargado: CRC correcto y 11033 blobs del baseline idénticos. Incluye docs CP00,
no los nuevos documentos CP01: obtener estos de la rama de trabajo.
Toolchain y logs previos ya no están disponibles; no interpretar sus rutas como archivos existentes.

Baseline recompilado: checkpoint ae0083036bca0fee1a6256286aad5fe2cc21882d.
Evidencia: libfile_9afb9883facc819195cf1f382c7dac41, Taremon_Tribrain_CP00b_Baseline.zip,
33222509 bytes, SHA256 330846ea69c2cead8d2694df635fc4f57e9adc0e63fee60274dbf644d2518f4b.
Incluye cinco JAR de baseline, XML, logs, manifiestos y soporte de build local;
los JAR no contienen ese soporte. El source sigue en GitHub y el ZIP CP00.

## Soporte local de build

El paquete CP00b contiene local-build-support/run-build.py y tooling/hostagent/HostAgent.java
con tooling/host.jar. Copiar ese soporte al mismo directorio padre que Taremon; preparar
OpenJDK21.0.2 en tooling/jdk-21.0.2 y Gradle8.12 en tooling/gradle-8.12.
El wrapper lee el proxy de la invocación y usa /etc/ssl/certs/java/cacerts; no contiene credenciales.
Actualizar releaseRevision al código que se valida antes de compilar. El agente solo actúa
sobre las dos clases de NeoForm señaladas en KNOWN_LIMITATIONS y no debe instalarse con los mods.
Usar QA nueva con eula=true para GameTests; respetar downloadAssets en un cache nuevo.

## Paquete CP02a completo verificado

Taremon_Tribrain_CP02a_Source_Jars_Evidence.zip
Biblioteca: libfile_08e0305109e88191a863c1b3fdd510d6.
177793499 bytes; SHA256 fe460ff0bc14756d4894e23e9a3363285e608e5d1bdd5ffd5d2ce749c5686be6.
Guardado confirmado y metadatos locales aplicados. ZIP local con CRC correcto, 11055
archivos de source/documentación, exactamente cinco JAR, XML, logs y soporte local.
Checkpoint empaquetado: 8c821f18804de32861935228cf60dcbccd0bc278.
Código compilado: b37b75ebb5935a2d90ae58038947fcbcc1eed480.
Extraer Taremon/ para recuperar el source sin historial; GitHub conserva el historial.
Leer STATUS.json: perfiles implementados; selección y ejecución tricerebro aún pendientes.
No confundir este checkpoint técnico con una entrega final de migración ni mezclar sus JAR
con otros de las mismas versiones nominales.

## Paquete CP02b completo

Taremon_Tribrain_CP02b_Source_Jars_Evidence.zip
Biblioteca: libfile_87cd3731f4648191a56ee66adcba0195.
177671217 bytes; SHA256 f1734b37b31d3bd161e30e37b4d5805545c2b4f2f4cede402f8fc04bd7f181db.
Guardado confirmado con metadatos locales aplicados. CRC local correcto: 11065 archivos
de source/documentación y cinco JAR, XML, manifiestos y soporte de build.
Checkpoint empaquetado e6728bf794691de37268d33248eace3fd9ad03e8; código compilado
02642f32ff6bf40bd0d91e9143c51bd6c2750c81. Los baselines gráficos/GameTest anteriores
conservan sus revisiones y recibos; no atribuirlos a la integración aún pendiente de CP02b.
Extraer Taremon/ o clonar la rama; leer STATUS.json y CHECKPOINTS.md antes de continuar.

## Recuperación del candidato CP03a tras mantenimiento

Código candidato 9c40bbe045bf2515bf0ae8eb0f6e39a8664c630c; tree cee03f0c83b9927094b0ba362b66019b8405f9f7.
El source CP02b se recuperó del paquete libfile_87cd3731f4648191a56ee66adcba0195,
verificando SHA256 y CRC, y se actualizaron los 14 archivos del candidato más KNOWN_LIMITATIONS
 y RECOVERY desde la revisión 9c40bbe. No se ha perdido código de producción.
Antes del mantenimiento se observó build de cinco módulos y 1737 normales aprobados,
y 16 GameTests focalizados (15 aprobados, un fallo de hábitat DEEP_HAGFISH ya registrado).
Los XML, JAR y logs de esa ejecución no llegaron a archivarse. La ronda completa mostró
cierre del servidor pero sus totales no se recogieron: no se declara ningún resultado final.
Se repite la validación para conservar evidencia completa. El último paquete compilado
recuperable sigue siendo CP02b hasta confirmar el nuevo recibo CP03a.

CP03a revalidado: cinco módulos y 1737 normales aprobados, salida 0, todas las 34 tareas
se ejecutaron en un entorno nuevo (5m50s incluyendo preparación; no es benchmark).
Evidencia ya conservada: Taremon_Tribrain_CP03a_Build_Evidence.zip,
libfile_b5f570ae72a0819193444b70379bbe9e; 33170421 bytes;
SHA256 5bd68f4da44c311e2df6dc6fbca3b151250ddd6086d02f75829347eb33288acc.
Incluye cinco JAR 9c40bbe, XML, logs y soporte local. El source completo actual está en GitHub;
para recuperar sin CLI, usar source CP02b y actualizar los 14 archivos de 9c40bbe más los
recibos documentales de la rama. El paquete CP03a completo con GameTests se añadirá al terminar.

## CP03a completo conservado

Taremon_Tribrain_CP03a_Source_Jars_Evidence.zip:
libfile_665bd5129cf48191886f5d5775078a7b, 178400733 bytes;
SHA256 e80bf50c3f99e50c9a07798156a5236961890472cc419bb328948f7c64f8eabb.
Guardado confirmado y metadatos locales aplicados. CRC local correcto; 11070 archivos de
source/documentación, cinco JAR y evidencia regenerada (XML, 617 resultados individuales,
logs completos, controles aislados y soporte de build). Snapshot ae2a4cbf2084cbe69ff70c2c03ca1c1d2c611062;
código compilado 9c40bbe045bf2515bf0ae8eb0f6e39a8664c630c.

Extraer Taremon/ para recuperar source sin historial; el historial sigue en la rama GitHub.
SOURCE_FILES_SHA256.json permite comprobar bytes. Leer STATUS y CURRENT_* antes de continuar.
1737 normales pasan; integración completa sigue con 37 fallos y dos nombres nuevos variables
sin atribución confirmada. Captura biológica conectada; BrainPipeline/ActionArbiter/ActionExecution
no controlan cuerpos todavía. No confundir este checkpoint con una migración completa.

CP03b build inicial guardado: libfile_df6daa5fa2308191a6b944b4e59dd714,
Taremon_Tribrain_CP03b_Build_Evidence.zip; 33172740 bytes;
SHA256 03c9c8afea004ff546f25baffd23751b54e8465a77eb073c84c78af70b50fb6d.
Código 127b3febf19ef1cda52e45847670c2a4ac1ec492, cinco JAR, XML de 1758 normales acumulados
(210 Core reutilizados), siete clases/contratos de ejecución y soporte local. Source en GitHub;
los nuevos GameTests y correcciones de reloj de fixtures continúan validándose.

CP03b build final: la misma referencia libfile_df6daa5fa2308191a6b944b4e59dd714 ahora
resuelve la versión1 (la versión0 anterior sigue en su historial). Archivo actual
file_0000000052ec81f4b72d8b951bc2d8ac; 33175687 bytes;
SHA256 8a16ab8515d19d2c5d1f404a3e66b477f45bcb5412d3571438d06ec05adde657.
Código final67727b60d8cf910710dd477af9f34fa3005bba73,1759 normales aprobados,22 nuevos.
No usar el hash de versión0 para verificar la versión1. La evidencia completa nueva registra
584/621 aprobados y37 fallidos, además del control CP03a de617 y los aislados.

## CP03b completo conservado antes de conectar el árbitro

Commit documental 870e5f626664acd6cf76cdf915d1f194b825709d; código 67727b6.
Taremon_Tribrain_CP03b_Source_Jars_Evidence.zip, libfile_4a4478666e8c8191adfa3c828f4683e9.
179156751 bytes; SHA256 d3f80c9f3e92d8cab414a4ec69fcad32fb6777f12f9e724d32da3d135bd3c151.
11082 archivos de source verificados contra el tree5137024; cinco JAR y toda la evidencia
CP03b, incluido control completo de CP03a. Guardado confirmado, CRC y metadatos locales correctos.

## Source reconstruido conservado y build repetido

Código17ebd004d9e96285608549d9390c5f63b061fbbb;11092 blobs verificados.
Source completo: libfile_f2c8a6beb488819180247a4a0027c869,144982896 bytes;
SHA256 c7ad3836e67534070ecd12037f5fd1214d4aa3b4c20e47fe03952f6bcc5017b8.
La reconstrucción pasa1780 normales y cinco módulos. GameTests624 en curso.
No usar los registros prunados como evidencia de esta revisión; ver REVALIDATED_BUILD.json.

## Estado comprobado después de f335459

Ver STATUS.json y CP03C_REPERTOIRE_*: cinco módulos,1780 normales aprobados;
focalizados5/6. Evidencia completa17ebd00 guardada en
libfile_b5aab76ca284819192df77e5db6834c9,361870 bytes,
SHA2562834850089a6c3db625528483b907b3da1c22557927ecb5481a2f8614436ec19.
El source/build f335459 tiene11094 blobs verificados,cinco JAR,178410696 bytes,
SHA2562c94c34eb10699abe8bb2b1bdc260f72ec2c82743bd328a40cafd62b4a92dc96.
El guardado de ese ZIP falló antes de crear un archivo: límite de almacenamiento.
Código y evidencia textual se mantienen enGitHub; no hay Library ID para ese ZIP.

Los cinco JAR f335459 y evidencia sí se guardaron en un paquete separado:
libfile_cedfb249c88881918aa31952b4a0dc08,33115049 bytes,
SHA256d01fd70503d7caab9b68d411304d80a4a9f9aee9fcda07a8f7059d0033ca60f5.
Focalizados completos guardados: libfile_dd5bfd228c048191b5ac80916c8313c0.
La cuota impidió únicamente el ZIP completo de178MB, no estos respaldos menores.
