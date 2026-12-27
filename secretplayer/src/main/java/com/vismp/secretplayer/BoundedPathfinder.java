package com.vismp.secretplayer;

import java.util.*;

/** Deterministic, bounded local A* planner. World safety is supplied by the caller. */
final class BoundedPathfinder {
    private BoundedPathfinder() {}
    record Node(int x, int z) {}
    private record QueueNode(Node node, double g, double h) { double f() { return g + h; } }

    static Optional<Node> nextStep(Node start, Node goal, int maxRadius, int maxExpanded,
                                   java.util.function.Predicate<Node> walkable,
                                   java.util.function.BiPredicate<Node, Node> edgeClear) {
        if (start == null || goal == null || walkable == null || edgeClear == null
                || maxRadius < 1 || maxRadius > 16 || maxExpanded < 1 || maxExpanded > 1024) {
            throw new IllegalArgumentException("Invalid bounded pathfinding inputs.");
        }
        if (start.equals(goal)) return Optional.empty();
        Comparator<QueueNode> order = Comparator.comparingDouble(QueueNode::f)
                .thenComparingDouble(QueueNode::h).thenComparingInt(q -> q.node().x())
                .thenComparingInt(q -> q.node().z());
        PriorityQueue<QueueNode> open = new PriorityQueue<>(order);
        Map<Node, Double> costs = new HashMap<>();
        Map<Node, Node> parent = new HashMap<>();
        Set<Node> closed = new HashSet<>();
        costs.put(start, 0.0);
        open.add(new QueueNode(start, 0.0, heuristic(start, goal)));
        Node reached = null;
        int expanded = 0;
        int[][] directions = {{0,-1},{1,0},{0,1},{-1,0},{1,-1},{1,1},{-1,1},{-1,-1}};
        while (!open.isEmpty() && expanded < maxExpanded) {
            QueueNode current = open.poll();
            if (!closed.add(current.node())) continue;
            if (current.node().equals(goal)) { reached = current.node(); break; }
            expanded++;
            for (int[] direction : directions) {
                Node next = new Node(current.node().x() + direction[0], current.node().z() + direction[1]);
                if (Math.abs(next.x() - start.x()) > maxRadius || Math.abs(next.z() - start.z()) > maxRadius
                        || closed.contains(next) || !walkable.test(next)
                        || !edgeClear.test(current.node(), next)) continue;
                boolean diagonal = direction[0] != 0 && direction[1] != 0;
                if (diagonal && (!walkable.test(new Node(current.node().x() + direction[0], current.node().z()))
                        || !walkable.test(new Node(current.node().x(), current.node().z() + direction[1])))) continue;
                double candidate = current.g() + (diagonal ? Math.sqrt(2.0) : 1.0);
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
        int dx = Math.abs(a.x() - b.x()), dz = Math.abs(a.z() - b.z());
        return Math.max(dx, dz) + (Math.sqrt(2.0) - 1.0) * Math.min(dx, dz);
    }
}
