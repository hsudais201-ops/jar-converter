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
    public record EntityOffset(double x,double z,float yaw) {}

    /** Transforms a fractional entity position and horizontal facing with the structure footprint. */
    public static EntityOffset applyEntity(double x,double z,double width,double depth,float yaw,
            StructureRotation rotation,Mirror mirror) {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(width)
                || !Double.isFinite(depth) || !Float.isFinite(yaw)
                || width <= 0 || depth <= 0 || x < 0 || x >= width || z < 0 || z >= depth) {
            throw new IllegalArgumentException("Entity coordinates or facing are outside structure bounds.");
        }
        if(mirror==Mirror.LEFT_RIGHT)z=depth-z;
        else if(mirror==Mirror.FRONT_BACK)x=width-x;
        double dx=-Math.sin(Math.toRadians(yaw)),dz=Math.cos(Math.toRadians(yaw));
        if(mirror==Mirror.LEFT_RIGHT)dz=-dz;
        else if(mirror==Mirror.FRONT_BACK)dx=-dx;
        double tx,tz,tdx,tdz;
        switch(rotation) {
            case CLOCKWISE_90->{tx=depth-z;tz=x;tdx=-dz;tdz=dx;}
            case CLOCKWISE_180->{tx=width-x;tz=depth-z;tdx=-dx;tdz=-dz;}
            case COUNTERCLOCKWISE_90->{tx=z;tz=width-x;tdx=dz;tdz=-dx;}
            default->{tx=x;tz=z;tdx=dx;tdz=dz;}
        }
        return new EntityOffset(tx,tz,(float)Math.toDegrees(Math.atan2(-tdx,tdz)));
    }

    public static org.bukkit.block.BlockFace transformFacing(org.bukkit.block.BlockFace face,
            StructureRotation rotation,Mirror mirror) {
        int x=face.getModX(),z=face.getModZ();
        if(mirror==Mirror.LEFT_RIGHT)z=-z;
        else if(mirror==Mirror.FRONT_BACK)x=-x;
        int tx,tz;
        switch(rotation) {
            case CLOCKWISE_90->{tx=-z;tz=x;}
            case CLOCKWISE_180->{tx=-x;tz=-z;}
            case COUNTERCLOCKWISE_90->{tx=z;tz=-x;}
            default->{tx=x;tz=z;}
        }
        for(org.bukkit.block.BlockFace candidate:org.bukkit.block.BlockFace.values())
            if(candidate.getModX()==tx&&candidate.getModZ()==tz&&candidate.getModY()==face.getModY())return candidate;
        return face;
    }

}
