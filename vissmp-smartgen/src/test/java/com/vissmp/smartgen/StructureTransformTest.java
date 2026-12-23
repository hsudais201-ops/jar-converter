package com.vissmp.smartgen;

import com.vissmp.smartgen.structure.StructureTransform;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class StructureTransformTest {
    @Test void clockwiseRotationSwapsRectangularBounds() {
        var point=StructureTransform.apply(0,0,4,2,StructureRotation.CLOCKWISE_90,Mirror.NONE);
        assertEquals(new StructureTransform.Offset(1,0),point);
        Set<StructureTransform.Offset> points=new HashSet<>();
        for(int x=0;x<4;x++)for(int z=0;z<2;z++)
            points.add(StructureTransform.apply(x,z,4,2,StructureRotation.CLOCKWISE_90,Mirror.NONE));
        assertEquals(8,points.size());
        assertTrue(points.stream().allMatch(p->p.x()>=0&&p.x()<2&&p.z()>=0&&p.z()<4));
    }
    @Test void quarterTurnsSwapFootprintDimensions() {\n        assertEquals(2, StructureTransform.transformedWidth(4,2,StructureRotation.CLOCKWISE_90));\n        assertEquals(4, StructureTransform.transformedDepth(4,2,StructureRotation.CLOCKWISE_90));\n        assertEquals(2, StructureTransform.transformedWidth(4,2,StructureRotation.COUNTERCLOCKWISE_90));\n        assertEquals(4, StructureTransform.transformedDepth(4,2,StructureRotation.COUNTERCLOCKWISE_90));\n    }\n    @Test void halfTurnsKeepFootprintDimensions() {\n        assertEquals(4, StructureTransform.transformedWidth(4,2,StructureRotation.CLOCKWISE_180));\n        assertEquals(2, StructureTransform.transformedDepth(4,2,StructureRotation.CLOCKWISE_180));\n    }\n    @Test void halfTurnKeepsOriginalBounds() {
        assertEquals(new StructureTransform.Offset(3,1),
            StructureTransform.apply(0,0,4,2,StructureRotation.CLOCKWISE_180,Mirror.NONE));
    }
    @Test void mirrorDoesNotChangeBounds() {
        assertEquals(new StructureTransform.Offset(0,0),
            StructureTransform.apply(0,1,4,2,StructureRotation.NONE,Mirror.LEFT_RIGHT));
        assertEquals(new StructureTransform.Offset(3,1),
            StructureTransform.apply(0,1,4,2,StructureRotation.NONE,Mirror.FRONT_BACK));
    }
    @Test void rejectsOutOfBoundsCoordinates() {
        assertThrows(IllegalArgumentException.class,
            ()->StructureTransform.apply(4,0,4,2,StructureRotation.NONE,Mirror.NONE));
    }
}