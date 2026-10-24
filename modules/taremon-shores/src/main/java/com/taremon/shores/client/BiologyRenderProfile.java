package com.taremon.shores.client;

/** Optional primitive counters only. No GPU readbacks or per-frame debug allocations. */
final class BiologyRenderProfile {
  static final boolean ENABLED=Boolean.getBoolean("taremon.render.profile");
  static long macroalgae,opaqueTotal,opaqueDrawn,opaqueCulled,rebuilt,reused,uploaded,updateNs,drawNs,probeRequests,probeSamples;
  static void report(org.slf4j.Logger logger,int frames) {
    if(!ENABLED)return;
    logger.info("Taremon biology (last {} frames): macroalgaeAvg={}, opaqueFacesConsidered={}, opaqueFacesDrawn={}, opaqueFacesCulled={}, pagesRebuilt={}, pagesReused={}, uploadedVertexBytes={}, updateCpuMs={}, drawCpuMs={}, lightProbeRequests={}, lightProbeSamples={}",
        frames,(double)macroalgae/frames,opaqueTotal,opaqueDrawn,opaqueCulled,rebuilt,reused,uploaded,updateNs/1_000_000.,drawNs/1_000_000.,probeRequests,probeSamples);
    macroalgae=opaqueTotal=opaqueDrawn=opaqueCulled=rebuilt=reused=uploaded=updateNs=drawNs=probeRequests=probeSamples=0;
  }
  private BiologyRenderProfile(){}
}
