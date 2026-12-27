import edu.princeton.cs.algs4.*;
import java.util.ArrayList;
import java.util.List;

class VerifyAlgs4 {
    static List<Integer> values(Iterable<Integer> input) {
        List<Integer> result = new ArrayList<>();
        input.forEach(result::add);
        return result;
    }
    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) {
        SeparateChainingHashST<String,Integer> ids = new SeparateChainingHashST<>();
        ids.put("A",0);
        ids.put("B",1);
        ids.put("C",2);
        check(ids.contains("C") && ids.get("C")==2);
        Queue<Integer> q = new Queue<>();
        q.enqueue(1);
        q.enqueue(2);
        check(q.dequeue()==1 && q.dequeue()==2 && q.isEmpty());
        Digraph g = new Digraph(3);
        g.addEdge(ids.get("A"),ids.get("B"));
        g.addEdge(ids.get("B"),ids.get("C"));
        check(g.V()==3 && g.E()==2 && g.indegree(2)==1 && g.outdegree(0)==1);
        check(values(g.reverse().adj(2)).equals(List.of(1)));
        Topological t = new Topological(g);
        DepthFirstOrder d = new DepthFirstOrder(g);
        check(t.hasOrder() && !new DirectedCycle(g).hasCycle());
        check(values(t.order()).equals(List.of(0,1,2)));
        check(values(d.pre()).equals(values(t.order())) && values(d.post()).equals(List.of(2,1,0)));
        check(values(d.reversePost()).equals(values(t.order())));
        System.out.println("PASS hash, FIFO, V=3 E=2, degrees, reverse, DFS " + values(t.order()));
        Digraph cyclic = new Digraph(g);
        cyclic.addEdge(2,0);
        DirectedCycle detector = new DirectedCycle(cyclic);
        check(!new Topological(cyclic).hasOrder() && detector.hasCycle());
        List<Integer> path = values(detector.cycle());
        check(path.size()==4 && path.get(0).equals(path.get(3)) && g.E()==2);
        for (int i=1;i<4;i++) check(values(cyclic.adj(path.get(i-1))).contains(path.get(i)));
        System.out.println("PASS no order, cycle " + path);
    }
}
