package com.vissmp.smartgen.structure;

import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;

/** Pure coordinate transform shared by manual placement and random generation. */
public final class StructureTransform {
    private StructureTransform() {}
    public record Offset(int x,int z) {}

    public static int transformedWidth(int width, int depth, StructureRotation rotation) {
        return isQuarterTurn(rotation) ? depth : width;
    }

    public static int transformedDepth(int width, int depth, StructureRotation rotation) {
        return isQuarterTurn(rotation) ? width : depth;
    }

    private static boolean isQuarterTurn(StructureRotation rotation) {
        return rotation == StructureRotation.CLOCKWISE_90
                || rotation == StructureRotation.COUNTERCLOCKWISE_90;
    }

    public static Offset apply(int x,int z,int width,int depth,StructureRotation rotation,Mirror mirror) {
        if(width<1||depth<1||x<0||x>=width||z<0||z>=depth) throw new IllegalArgumentException("Coordinates are outside the structure bounds.");
        if(mirror==Mirror.LEFT_RIGHT) z=depth-1-z;
        else if(mirror==Mirror.FRONT_BACK) x=width-1-x;
        return switch(rotation) {
            case CLOCKWISE_90 -> new Offset(depth-1-z,x);
            case CLOCKWISE_180 -> new Offset(width-1-x,depth-1-z);
            case COUNTERCLOCKWISE_90 -> new Offset(z,width-1-x);
            default -> new Offset(x,z);
        };
    }
}
