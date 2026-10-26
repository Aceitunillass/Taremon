# Deferred decision diagnostics

Candidate checkpoint, not yet compiled or validated. Numerical score details replace the
legacy selector's reads from JSON. Candidate trace fields are captured from immutable values
and materialized only on inspection; preflight and continuation append deferred annotations.
The inspector-facing JSON API remains available. No physiology, genetics, score formula,
physical gate or selection policy changes are intended.

The source is staged separately while revision 99a5ddb is being rebuilt after workspace
maintenance. That build must not be reported as validation of this later checkpoint.

Tests cover deferred ordering, one-time materialization, actual registry/preflight without
candidate JSON, no sensor resampling on inspection, stable captured time/revision and legacy
numeric scoring. Existing score/selection tests remain unchanged. CPU/FPS improvements are
not claimed without measurement.
