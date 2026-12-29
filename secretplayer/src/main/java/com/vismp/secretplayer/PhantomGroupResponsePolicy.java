package com.vismp.secretplayer;

/**
 * Deterministic per-actor reactions to a target approaching or fleeing a coordinated group.
 * Inputs are horizontal movement and the vector from target to actor; no Bukkit types are used.
 */
final class PhantomGroupResponsePolicy {
    enum Response { NONE, RETREAT, HOLD, DISPERSE_LEFT, DISPERSE_RIGHT }

    private PhantomGroupResponsePolicy() { }

    static Response choose(double moveX, double moveZ, double actorX, double actorZ,
                           int rank, int count) {
        if (!finite(moveX, moveZ, actorX, actorZ) || rank < 0 || count < 1 || rank >= count) {
            return Response.NONE;
        }
        double movement = Math.hypot(moveX, moveZ);
        double actorDistance = Math.hypot(actorX, actorZ);
        if (movement < 0.16 || actorDistance < 0.25) return Response.NONE;
        double dot = (moveX * actorX + moveZ * actorZ) / (movement * actorDistance);
        if (dot > 0.55) return rank == 0 ? Response.RETREAT : Response.HOLD;
        if (dot < -0.65) {
            if (count == 1) return Response.RETREAT;
            if (rank == 0) return Response.DISPERSE_LEFT;
            if (rank == count - 1) return Response.DISPERSE_RIGHT;
            return Response.HOLD;
        }
        return Response.NONE;
    }

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }
}
