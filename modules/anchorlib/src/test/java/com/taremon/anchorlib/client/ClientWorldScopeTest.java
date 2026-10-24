package com.taremon.anchorlib.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class ClientWorldScopeTest {
 @Test void identityChangesEvenIfWorldsShareDimensionOrEquality(){var scope=new ClientWorldScope();assertFalse(scope.changed(null));var first=new String("same dimension");var second=new String("same dimension");assertTrue(scope.changed(first));assertFalse(scope.changed(first));assertTrue(scope.changed(second));assertFalse(scope.changed(second));assertTrue(scope.changed(null));assertFalse(scope.changed(null));assertTrue(scope.changed(first));}
}
