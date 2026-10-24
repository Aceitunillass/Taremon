package com.taremon.shores.fauna;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import com.taremon.shores.ecology.SpongeRules;
class SpongeBoneRateTest{@Test void slowAndBoundedAtHighSpeed(){assertEquals(.0001,SpongeRules.boneBudget(20),1e-12);assertEquals(.002,SpongeRules.boneBudget(2000));assertEquals(0,SpongeRules.boneBudget(0));}}
