# Entradas de edición

`reference/shrimp` contiene las mallas y atlas de entrada inmutables que utiliza `tools/assets/shrimp.py`. No son recursos de ejecución y no deben copiarse directamente a un resource pack.

Las mallas actuales se editan importando los `.geo.json` de `modules/taremon-shores/src/main/resources/assets/taremon_shores/geo` en Blockbench, junto con su atlas y sus animaciones. Esos archivos son la fuente autoritativa del render. Los antiguos `.bbmodel` exportados antes de las revisiones de UV y articulaciones se han retirado para evitar editar versiones desfasadas.

`reference/native-anatomy.zip` contiene exclusivamente las geometrías, atlas y animaciones de entrada utilizados por `tools/assets/native_anatomy.py`. Es una referencia comprimida de generación, no un paquete para instalar. Evita aplicar dos veces el crecimiento a los recursos actuales y conserva las paletas por cara, variantes, cadáveres y máscaras emisivas.
