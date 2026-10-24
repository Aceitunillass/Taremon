package com.taremon.anchorlib.time;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class SimulationCalendarDisplayTest {
 @Test void ageAndDatesUseTheSameConfiguredLocalDay(){for(long day:new long[]{5600,24000,12000}){assertEquals("1 day 0 h",SimulationCalendar.duration(day,day));assertEquals(new SimulationCalendar.Date(2,0,0),SimulationCalendar.date(day,day));assertEquals("6 h 0 min",SimulationCalendar.duration(day/4.,day));assertEquals("30 min",SimulationCalendar.duration(day/48.,day));}}
 @Test void ageStartsAtZeroWhileCalendarStartsOnDayOne(){assertEquals("0 min",SimulationCalendar.duration(0));assertEquals(new SimulationCalendar.Date(1,0,0),SimulationCalendar.date(0));}
 @Test void pauseAndSpeedAffectClockAndAgeTogether(){var clock=new SimulationClock();var age=new SimulationTime();clock.rate(0);for(int i=0;i<20;i++){clock.advance(i,true);age.advance(clock.deltaUnits());}assertEquals(0,age.now());clock.rate(6);for(int i=20;i<120;i++){clock.advance(i,true);age.advance(clock.deltaUnits());}assertEquals(clock.now(),age.now());assertEquals(SimulationCalendar.duration(clock.now(),1200),SimulationCalendar.duration(age.now(),1200));}
}
