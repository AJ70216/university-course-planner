package courseplanner;

import edu.princeton.cs.algs4.DepthFirstOrder;
import edu.princeton.cs.algs4.Digraph;
import edu.princeton.cs.algs4.DirectedCycle;
import edu.princeton.cs.algs4.Queue;
import edu.princeton.cs.algs4.Topological;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CoursePlanner {
    public OrderResult dfsOrder(Digraph graph) {
        Topological dfs = new Topological(graph);
        if (!dfs.hasOrder()) return new OrderResult(false, List.of());
        List<Integer> order = new ArrayList<>(graph.V());
        for (int v : dfs.order()) order.add(v);
        return new OrderResult(true, order);
    }

    /** Project implementation of Kahn's algorithm. Princeton supplies the graph and FIFO. */
    public OrderResult kahnOrder(Digraph graph) {
        int[] remaining = new int[graph.V()];
        Queue<Integer> ready = new Queue<>();
        List<Integer> order = new ArrayList<>(graph.V());
        for (int v = 0; v < graph.V(); v++) {
            remaining[v] = graph.indegree(v);
            if (remaining[v] == 0) ready.enqueue(v);
        }
        // Each outgoing edge removes one unmet prerequisite exactly once.
        while (!ready.isEmpty()) {
            int course = ready.dequeue();
            order.add(course);
            for (int next : graph.adj(course)) {
                remaining[next]--;
                if (remaining[next] == 0) ready.enqueue(next);
            }
        }
        // A stalled queue can leave cycle members and their dependents unprocessed.
        return new OrderResult(order.size() == graph.V(), order);
    }

    /** Check coverage, uniqueness, range and the direction of every edge. */
    public boolean isValidOrder(Digraph graph, OrderResult result) {
        if (!result.hasOrder() || result.getOrder().size() != graph.V()) return false;
        int[] position = new int[graph.V()];
        Arrays.fill(position, -1);
        int i = 0;
        for (int v : result.getOrder()) {
            if (v < 0 || v >= graph.V() || position[v] != -1) return false;
            position[v] = i++;
        }
        for (int v = 0; v < graph.V(); v++) {
            for (int w : graph.adj(v)) if (position[v] >= position[w]) return false;
        }
        return true;
    }

    List<Course> labels(GraphSnapshot s, Iterable<Integer> vertices) {
        List<Course> result = new ArrayList<>();
        for (int v : vertices) result.add(s.courseAt(v));
        return List.copyOf(result);
    }

    public List<Course> findCycle(GraphSnapshot s) {
        DirectedCycle detector = new DirectedCycle(s.graph());
        return detector.hasCycle() ? labels(s, detector.cycle()) : List.of();
    }

    private void requireDag(GraphSnapshot s) {
        List<Course> cycle = findCycle(s);
        if (!cycle.isEmpty()) {
            throw new IllegalArgumentException("Circular prerequisites: " +
                    String.join(" -> ", cycle.stream().map(Course::getCode).toList()) +
                    ". Remove a cycle edge first.");
        }
    }

    public List<Course> directPrerequisites(GraphSnapshot s, String code) {
        int v = s.indexOf(code);
        return labels(s, s.graph().reverse().adj(v));
    }

    public List<Course> eligible(GraphSnapshot s, Collection<String> completedCodes) {
        requireDag(s);
        boolean[] done = new boolean[s.vertexCount()];
        for (String code : completedCodes) done[s.indexOf(code)] = true;
        Digraph incoming = s.graph().reverse();
        List<Course> available = new ArrayList<>();
        for (int v = 0; v < s.vertexCount(); v++) {
            if (done[v]) continue;
            boolean ready = true;
            for (int prerequisite : incoming.adj(v)) {
                if (!done[prerequisite]) {
                    ready = false;
                    break;
                }
            }
            if (ready) available.add(s.courseAt(v));
        }
        return List.copyOf(available);
    }

    public Map<String, List<Course>> dependencies(GraphSnapshot s) {
        Map<String, List<Course>> result = new LinkedHashMap<>();
        for (int v = 0; v < s.vertexCount(); v++) {
            result.put(s.courseAt(v).getCode(), labels(s, s.graph().adj(v)));
        }
        return result;
    }

    public Map<String, List<Course>> dfsTrace(GraphSnapshot s) {
        requireDag(s);
        DepthFirstOrder trace = new DepthFirstOrder(s.graph());
        Map<String, List<Course>> result = new LinkedHashMap<>();
        result.put("Preorder", labels(s, trace.pre()));
        result.put("Postorder", labels(s, trace.post()));
        result.put("Reverse postorder", labels(s, trace.reversePost()));
        return result;
    }
}
