package com.taremon.shores.client;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ShellMaterialPassesTest {
 static final class SharedBuffer {
  int generation;final List<String> vertices=new ArrayList<>();
  java.util.function.Consumer<String> acquire(boolean living){int acquired=++generation;return vertex->{if(acquired!=generation)throw new IllegalStateException("Not building!");vertices.add((living?"sponge:":"mineral:")+vertex);};}
 }
 @Test void mixedShellCompletesEachMaterialBeforeSharedBuilderSwitch(){
  var buffer=new SharedBuffer();
  ShellMaterialPasses.draw(true,buffer::acquire,(living,out)->{for(String valve:List.of("lower","upper"))out.accept(valve);});
  assertEquals(List.of("mineral:lower","mineral:upper","sponge:lower","sponge:upper"),buffer.vertices);
 }
 @Test void unchangedShellNeverRequestsSpongeBuffer(){
  var buffer=new SharedBuffer();ShellMaterialPasses.draw(false,buffer::acquire,(living,out)->out.accept("complete"));
  assertEquals(1,buffer.generation);assertEquals(List.of("mineral:complete"),buffer.vertices);
 }
 @Test void fixtureReproducesInvalidatedConsumerCrash(){
  var buffer=new SharedBuffer();var mineral=buffer.acquire(false);buffer.acquire(true);
  assertThrows(IllegalStateException.class,()->mineral.accept("vertex"));
 }
}
