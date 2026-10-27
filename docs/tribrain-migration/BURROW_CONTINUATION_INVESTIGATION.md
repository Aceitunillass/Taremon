# Burrow continuation regression investigation

Two historical cases pass fbbfac6 and fail 6a76072 onward. The uncached-emergency case called the redundant uncachedBody override directly; after its removal this invoked a no-op base hook rather than the production entry. It now calls localBehavior while retaining the exact action/physical phase assertions. The real-tick burial case retains its physical descent assertion and now emits phase, goal, executor lifecycle, decision and fields on failure. No regression is declared fixed without current execution results.
