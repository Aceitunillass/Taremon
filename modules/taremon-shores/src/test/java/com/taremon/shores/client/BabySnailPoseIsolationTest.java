package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.ecology.ShoreMorph;
import java.nio.file.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.*;

class BabySnailPoseIsolationTest {
  private BakedGeoModel load() throws Exception {
    var resources=(ResourceManager)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class[]{ResourceManager.class},(p,m,a)->{
          if(m.getName().equals("getResource")||m.getName().equals("getResourceOrThrow")) {
            var id=(ResourceLocation)a[0];
            var r=new Resource((net.minecraft.server.packs.PackResources)null,
                ()->Files.newInputStream(Path.of("src/main/resources/assets/taremon_shores").resolve(id.getPath())));
            return m.getName().equals("getResource")?Optional.of(r):r;
          }
          throw new UnsupportedOperationException(m.getName());
        });
    var model=software.bernie.geckolib.loading.FileLoader.loadModelFile(
        ResourceLocation.parse("taremon_shores:geo/baby/turban_snail.geo.json"),resources);
    return new software.bernie.geckolib.loading.object.BakedModelFactory.Builtin()
        .constructGeoModel(software.bernie.geckolib.loading.object.GeometryTree.fromModel(model));
  }
  private void collect(GeoBone bone,List<GeoBone> out) {
    out.add(bone);for(var child:bone.getChildBones())collect(child,out);
  }
  @Test void sharedSnailBonesCannotCarryVisibilityScaleOrOffsetsIntoTheNextIndividual() throws Exception {
    var model=load();var bones=new ArrayList<GeoBone>();
    // Production GeoModel registers the baked model before invoking custom animations.
    new software.bernie.geckolib.animation.AnimationProcessor<>(null).setActiveModel(model);
    for(var root:model.topLevelBones())collect(root,bones);
    for(int frame=0;frame<120;frame++) {
      // Simulate state left in the baked model by retraction, a reaction or a coordinated scene.
      for(var bone:bones) {
        bone.setHidden(true);bone.setChildrenHidden(true);
        bone.updatePosition(20,30,40);bone.updateScale(0,0,0);bone.updateRotation(1,2,3);
      }
      BabyPose.resetBones(bones);
      for(var bone:bones) {
        var initial=bone.getInitialSnapshot();
        assertEquals(Boolean.TRUE.equals(bone.shouldNeverRender()),bone.isHidden());
        assertFalse(bone.isHidingChildren());
        assertEquals(initial.getScaleX(),bone.getScaleX());
        assertEquals(initial.getOffsetZ(),bone.getPosZ());
        assertEquals(initial.getRotZ(),bone.getRotZ(),"Authored velar lobe angles survive the reset");
      }
    }
  }
  @Test void startleAndRecoveryRestoreEyesWithoutChangingDeliberateRestAndRetraction() {
    for(String state:List.of("STARTLE","EXPLORE","FLEE"))
      assertFalse(BabyPose.at(ShoreMorph.TURBAN_SNAIL,state,3,false,false).get("eyes").hidden(),state);
    assertTrue(BabyPose.at(ShoreMorph.TURBAN_SNAIL,"REST",3,false,false).get("eyes").hidden());
    assertTrue(BabyPose.at(ShoreMorph.TURBAN_SNAIL,"RETRACTED",3,false,false).get("eyes").hidden(),
        "Actual shelter retraction remains unchanged");
  }
}
