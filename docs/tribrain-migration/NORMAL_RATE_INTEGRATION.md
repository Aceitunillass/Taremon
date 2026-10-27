# Integration at the normal server tick rate

The full isolated suite now uses 20 TPS, matching normal server operation. Individual test tick deadlines, assertions and physical rates remain unchanged. Earlier 100-TPS runs expose fixtures measuring before asynchronous server entity visibility, including bodies with age/entityTicks still zero. Results at either rate remain evidence, not interchangeable bug-fix counts or performance measurements.

The shell manipulation fixture now waits for both actors and its prop to appear in actual server entity lookup before starting its one-shot scene measurement; it does not manually tick entities or repeat failed transactions. Its existing test timeout is unchanged. Scene start can accept live references before tick's UUID lookup can resolve them; the scene itself still aborts on genuinely unavailable actors.
