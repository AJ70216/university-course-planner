package courseplanner;

import edu.princeton.cs.algs4.Digraph;
import edu.princeton.cs.algs4.SeparateChainingHashST;
import java.util.List;

/** One isolated analysis graph in current course insertion order. */
public final class GraphSnapshot {
    private final List<Course> byIndex;
    private final SeparateChainingHashST<String, Integer> indexByCode = new SeparateChainingHashST<>();
    private final Digraph graph;

    GraphSnapshot(List<Course> courses, List<Prerequisite> pairs) {
        byIndex = List.copyOf(courses);
        graph = new Digraph(byIndex.size());
        for (int i = 0; i < byIndex.size(); i++) indexByCode.put(courseAt(i).getCode(), i);
        for (Prerequisite pair : pairs) {
            graph.addEdge(indexByCode.get(pair.getPrerequisiteCode()), indexByCode.get(pair.getDependentCode()));
        }
    }

    public int indexOf(String input) {
        String code = Course.normalize(input);
        Integer index = indexByCode.get(code);
        if (index == null) throw new IllegalArgumentException("Unknown course: " + code);
        return index;
    }

    public Course courseAt(int index) { return byIndex.get(index); }
    public int vertexCount() { return graph.V(); }
    public int edgeCount() { return graph.E(); }

    // Package algorithms and tests must treat this graph as read-only.
    Digraph graph() { return graph; }
}
