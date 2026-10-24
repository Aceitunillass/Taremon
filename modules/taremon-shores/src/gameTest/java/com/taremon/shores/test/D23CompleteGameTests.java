package com.taremon.shores.test;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.shores.entity.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_shores") @PrefixGameTestTemplate(false)
public final class D23CompleteGameTests {
 @GameTest(template="empty",timeoutTicks=20) public static void legacyMurexIdsResolveAndPreservePhenotype(GameTestHelper h){String[] old={"murex","banded_dye_murex","spiny_dye_murex","dog_winkle"};for(int i=0;i<old.length;i++){var id=ResourceLocation.fromNamespaceAndPath("taremon_shores",old[i]);h.assertTrue(BuiltInRegistries.ENTITY_TYPE.get(id)==ShoreContent.CREATURES.get(ShoreMorph.MUREX).get(),"Old entity registry key resolves to canonical MUREX");h.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("taremon_shores",old[i]+"_spawn_egg"))==BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("taremon_shores","murex_spawn_egg")),"Old egg aliases resolve to one canonical item");var c=ShoreContent.CREATURES.get(ShoreMorph.MUREX).get().create(h.getLevel());var legacy=c.saveWithoutId(new CompoundTag());legacy.remove("Genome17");legacy.putString("MorphId",id.toString());c.load(legacy);h.assertTrue(c.morph()==ShoreMorph.MUREX&&c.genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT)==i,"NBT identity converted with original phenotype");var saved=c.saveWithoutId(new CompoundTag());var copy=ShoreContent.CREATURES.get(ShoreMorph.MUREX).get().create(h.getLevel());copy.load(saved);h.assertTrue(copy.genetics.genome().equals(c.genetics.genome()),"Migrated genotype stable on next load");c.discard();copy.discard();}h.succeed();}
 @GameTest(template="empty",timeoutTicks=20) public static void persistentShellHolesAreRealFragments(GameTestHelper h){var shell=ShoreContent.SHELL.get().create(h.getLevel());shell.kind("murex_shell");shell.step(shell.total());shell.removeFragment(10);shell.replaceFragment(20);var saved=shell.saveWithoutId(new CompoundTag());var copy=ShoreContent.SHELL.get().create(h.getLevel());copy.load(saved);h.assertTrue(!copy.fragmentPresent(10)&&copy.voxels.living(20,copy.step()),"Localized damage and living replacement survive actual entity save/load");h.assertTrue(copy.mineralFragments()==copy.total()-2,"One hole and one converted voxel debit exactly the shared material");copy.step(copy.total());h.assertTrue(!copy.fragmentPresent(10),"Growth prefix cannot repair persistent hole");shell.discard();copy.discard();h.succeed();}
}
