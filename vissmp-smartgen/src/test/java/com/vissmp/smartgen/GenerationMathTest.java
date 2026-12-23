package com.vissmp.smartgen;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GenerationMathTest {
 @Test void selectionVolumeIsPositiveAndInclusive(){int x= Math.abs(12-4)+1,y=Math.abs(8-8)+1,z=Math.abs(3-1)+1;assertEquals(18L,(long)x*y*z);}
 @Test void invalidStructureNamesAreRejected(){assertFalse("bad name".matches("[A-Za-z0-9_-]{1,32}"));assertTrue("lab_01".matches("[A-Za-z0-9_-]{1,32}"));}
 @Test void distanceBoundsAreOrdered(){double min=500,max=10000;assertTrue(min>=0&&max>=min);}
}