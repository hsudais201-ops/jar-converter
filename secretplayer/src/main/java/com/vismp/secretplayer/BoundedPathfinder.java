package com.vismp.secretplayer;

import java.util.*;

/** Deterministic, bounded 3D A* planner. World safety is supplied by the caller. */
final class BoundedPathfinder {
    private BoundedPathfinder() {}
    record Node(int x, int y, int z) {}
    private record QueueNode(Node node, double g, double h) { double f() { return g + h; } }

    static Optional<Node> nextStep(Node start, Node goal, int maxRadius, int maxVertical,
                                   int maxExpanded, java.util.function.Predicate<Node> walkable,
                                   java.util.function.BiPredicate<Node, Node> edgeClear) {
        if (start == null || goal == null || walkable == null || edgeClear == null
                || maxRadius < 1 || maxRadius > 16 || maxVertical < 0 || maxVertical > 4
                || maxExpanded < 1 || maxExpanded > 1024) {
            throw new IllegalArgumentException("Invalid bounded pathfinding inputs.");
        }
        if (start.equals(goal)) return Optional.empty();
        // A destination directly above/below the start is not a valid walking goal.
        if (start.x() == goal.x() && start.z() == goal.z()) return Optional.empty();
        Comparator<QueueNode> order = Comparator.comparingDouble(QueueNode::f)
                .thenComparingDouble(QueueNode::h).thenComparingInt(q -> q.node().x())
                .thenComparingInt(q -> q.node().y()).thenComparingInt(q -> q.node().z());
        PriorityQueue<QueueNode> open = new PriorityQueue<>(order);
        Map<Node, Double> costs = new HashMap<>();
        Map<Node, Node> parent = new HashMap<>();
        Set<Node> closed = new HashSet<>();
        costs.put(start, 0.0);
        open.add(new QueueNode(start, 0.0, heuristic(start, goal)));
        Node reached = null;
        int expanded = 0;
        while (!open.isEmpty() && expanded < maxExpanded) {
            QueueNode current = open.poll();
            if (!closed.add(current.node())) continue;
            if (current.node().equals(goal)) { reached = current.node(); break; }
            expanded++;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    if (Math.abs(dy) > 1 || (dx == 0 && dz == 0)) continue;
                    Node next = new Node(current.node().x() + dx, current.node().y() + dy,
                            current.node().z() + dz);
                    if (Math.abs(next.x() - start.x()) > maxRadius
                            || Math.abs(next.z() - start.z()) > maxRadius
                            || Math.abs(next.y() - start.y()) > maxVertical
                            || closed.contains(next) || !walkable.test(next)
                            || !edgeClear.test(current.node(), next)) continue;
                    boolean diagonal = dx != 0 && dz != 0;
                    if (diagonal && (!walkable.test(new Node(current.node().x() + dx,
                            current.node().y(), current.node().z()))
                            || !walkable.test(new Node(current.node().x(),
                            current.node().y(), current.node().z() + dz)))) continue;
                    double candidate = current.g() + Math.sqrt(dx * dx + dz * dz + 2.0 * dy * dy);
                    if (candidate >= costs.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;
                    costs.put(next, candidate); parent.put(next, current.node());
                    open.add(new QueueNode(next, candidate, heuristic(next, goal)));
                }
        }
        if (reached == null) return Optional.empty();
        Node cursor = reached;
        while (parent.containsKey(cursor) && !parent.get(cursor).equals(start)) cursor = parent.get(cursor);
        return parent.containsKey(cursor) ? Optional.of(cursor) : Optional.empty();
    }

    private static double heuristic(Node a, Node b) {
        int dx = Math.abs(a.x() - b.x()), dy = Math.abs(a.y() - b.y()), dz = Math.abs(a.z() - b.z());
        return Math.sqrt(dx * dx + dz * dz + 2.0 * dy * dy);
    }
}
