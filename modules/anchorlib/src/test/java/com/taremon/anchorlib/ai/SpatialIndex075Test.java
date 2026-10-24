package com.taremon.anchorlib.ai;
import java.util.*;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SpatialIndex075Test {
 @Test void invalidBucketSizeCannotCreateAnUnusableIndex(){for(double n:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY})assertThrows(IllegalArgumentException.class,()->new SpatialIndex<String>(n));}
 @Test void nonfiniteQueriesAreRejectedBeforeBucketIteration(){var s=new SpatialIndex<String>(4);s.update(new UUID(75,1),0,0,0,"a");for(double n:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY}){assertTrue(s.query(n,0,0,1,8,v->true).isEmpty());assertTrue(s.query(0,n,0,1,8,v->true).isEmpty());assertTrue(s.query(0,0,n,1,8,v->true).isEmpty());assertTrue(s.query(0,0,0,n,8,v->true).isEmpty());}}
 @Test void aFinitePointInTheExtremeIntegerBucketTerminatesWithoutCounterWraparound(){assertTimeoutPreemptively(Duration.ofSeconds(2),()->{var s=new SpatialIndex<String>(1);s.update(new UUID(75,1),1e20,1e20,1e20,"a");assertEquals(List.of("a"),s.query(1e20,1e20,1e20,0,1,v->true));});}
 @Test void ordinaryNearestSelectionAndBucketMovementKeepTheirResults(){var s=new SpatialIndex<String>(4);var id=new UUID(75,1);s.update(id,1,0,0,"a");s.update(new UUID(75,2),2,0,0,"b");assertEquals(List.of("a","b"),s.query(0,0,0,3,2,v->true));s.update(id,10,0,0,"a");assertEquals(List.of("b"),s.query(0,0,0,3,2,v->true));}
}
