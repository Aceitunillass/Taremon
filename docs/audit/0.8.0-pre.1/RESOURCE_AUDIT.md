# Auditoría de recursos

Comparación con el SOURCE SNAIL_LAYERS_ALGAE2 adjunto (SHA-256 en invariants.json):

- 6,392 recursos de producción contabilizados.
- 6,388 conservados byte a byte; cuatro descriptores META-INF/neoforge.mods.toml cambian por versionado.
- Los 6,258 assets artísticos permanecen idénticos: 4,331 PNG, 1,862 JSON, cinco mcmeta, cinco shaders de vértices, cinco shaders de fragmentos y 50 OGG.
- No se elimina fauna, fenotipos, geometrías, texturas, sonidos, animaciones ni transparencias.
- El script estructural examinó 1,276 geometrías, 25,351 huesos y 33,244 cubos: cero hallazgos de los tipos que detecta (referencias de hueso, ciclos, cubos degenerados/idénticos y rangos UV básicos).
- source_audit.py parseó 1,989 JSON y comprobó 635 referencias de modelos/texturas/sonidos, además del contrato completo de recursos y su empaquetado. Los consumidores dinámicos de geometrías, texturas y animaciones tienen cobertura JUnit adicional.

El contrato runtime-resource-contract.json es una comparación histórica contra 0.1.9-r5; sus recuentos de recursos modificados/eliminados describen esa historia del source recibido, no cambios nuevos de esta auditoría. Para comparar esta entrega con el último adjunto se usa exclusivamente invariants.json. Solo se actualizaron cuatro hashes de metadatos del contrato histórico.

La defensa de conchas valida ausencia, JSON incompleto y vectores no finitos; diagnostica la ruta y permite reintento tras recarga. Los casos válidos conservan matemáticas, profundidad y geometría. El manifiesto de restos se publica completo o falla con ruta; no queda un mapa parcial reutilizable.

Ninguno de estos análisis demuestra ausencia de toda intersección visual durante animación. Las regresiones nativas y capturas cubren escenarios concretos, detallados en TEST_RESULTS.md. No se rediseñaron assets para conseguir aprobar la auditoría ni se refrescaron sus baselines visuales.
