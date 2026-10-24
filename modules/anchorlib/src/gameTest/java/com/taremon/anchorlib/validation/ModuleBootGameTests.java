package com.taremon.anchorlib.validation;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.fml.ModList;
import java.util.*;
/** Opt-in boot probe using generic configured module IDs; excluded from installed Core. */
@GameTestHolder("anchorlib") @PrefixGameTestTemplate(false)
public final class ModuleBootGameTests {
 @GameTest(template="module_empty",templateNamespace="anchorlib",timeoutTicks=20)
 public static void requestedModuleSetBootsWithoutConsumerDependencies(GameTestHelper h){
  var expected=Set.of(System.getProperty("taremon.validation.mods","anchorlib").split(","));
  for(String id:expected)h.assertTrue(ModList.get().isLoaded(id),"Requested module loaded: "+id);
  for(var mod:ModList.get().getMods()){String id=mod.getModId();if(id.startsWith("anchorlib")||id.equals("taremon_shores"))h.assertTrue(expected.contains(id),"No unrequested project module loaded: "+id);}
  h.succeed();
 }
}
