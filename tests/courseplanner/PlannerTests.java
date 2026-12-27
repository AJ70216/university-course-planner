package courseplanner;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;

public final class PlannerTests {
    private static int checks;

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
        checks++;
    }

    private static void equal(Object actual, Object expected, String description) {
        check(Objects.equals(actual, expected), description + " expected " + expected + ", observed " + actual);
    }

    private static void reject(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            check(!expected.getMessage().isBlank(), "validation message");
            return;
        }
        throw new AssertionError("Expected invalid input to be rejected");
    }

    // Each letter is a course and each two-letter pair is one directed edge.
    private static Curriculum fixture(String codes, String... edges) {
        Curriculum c = new Curriculum();
        for (String code : codes.split("")) c.addCourse(code, "Course " + code);
        for (String pair : edges) c.addPrerequisite(pair.substring(0, 1), pair.substring(1));
        return c;
    }

    private static void edits() {
        Curriculum c = fixture("ABCD", "AB", "BC", "DB", "AD");
        GraphSnapshot old = c.snapshot();
        c.removeCourse(" b ");
        c.addCourse(" cs-1 ", "  Computing  ");
        GraphSnapshot s = c.snapshot();
        equal(s.vertexCount(), 4, "course count");
        equal(s.edgeCount(), 1, "surviving edges");
        equal(s.indexOf("c"), 1, "remapping");
        equal(s.graph().adj(0).iterator().next(), s.indexOf("D"), "surviving edge");
        equal(s.courseAt(3).toString(), "CS-1 (Computing)", "normalization");
        reject(() -> s.indexOf("B"));
        equal(old.indexOf("B"), 1, "old snapshot");
        equal(old.edgeCount(), 4, "old edges");
        System.out.println("T-B PASS | removed B and 3 incident edges, preserved A->D, remapped C to 1");
    }

    private static void invalid() {
        Curriculum c = fixture("AB", "AB");
        reject(() -> c.addCourse(" a ", "Other"));
        for (String code : new String[]{null, "", "-x", "a b", "a!", "a".repeat(21)}) {
            reject(() -> c.addCourse(code, "Bad"));
        }
        for (String title : new String[]{null, " ", "X\t", "x\ny", "x\ry"}) reject(() -> c.addCourse("C", title));
        reject(() -> c.addPrerequisite("a", " B "));
        reject(() -> c.addPrerequisite("a", "A"));
        reject(() -> c.addPrerequisite("X", "B"));
        reject(() -> c.addPrerequisite("A", "X"));
        reject(() -> c.removeCourse("X"));
        reject(() -> c.removePrerequisite("B", "A"));
        reject(() -> c.removePrerequisite("X", "B"));
        equal(c.courseCount(), 2, "unchanged count");
        equal(c.edgeCount(), 1, "unchanged edge count");
        equal(c.snapshot().graph().indegree(1), 1, "A->B retained");
        System.out.println("T-K edits PASS | malformed and duplicate edits rejected, A->B intact");
    }

    private static final CoursePlanner planner = new CoursePlanner();

    private static List<String> codes(List<Course> courses) {
        return courses.stream().map(Course::getCode).toList();
    }

    private static void dag(GraphSnapshot s) {
        check(planner.isValidOrder(s.graph(), planner.dfsOrder(s.graph())), "DFS order");
        check(planner.isValidOrder(s.graph(), planner.kahnOrder(s.graph())), "Kahn order");
        equal(planner.findCycle(s), List.of(), "DAG has no cycle");
    }

    private static void cycle(GraphSnapshot s, String... members) {
        for (OrderResult result : List.of(planner.dfsOrder(s.graph()), planner.kahnOrder(s.graph()))) {
            check(!result.hasOrder(), "cyclic graph rejected");
            equal(result.getOrder(), List.of(), "no prefix");
            check(!planner.isValidOrder(s.graph(), result), "cycle cannot validate");
        }
        List<String> path = codes(planner.findCycle(s));
        equal(path.size(), members.length + 1, "path length");
        equal(path.get(0), path.get(path.size()-1), "cycle closes");
        equal(new HashSet<>(path), Set.of(members), "exact members");
        for (int i = 1; i < path.size(); i++) {
            check(codes(planner.dependencies(s).get(path.get(i-1))).contains(path.get(i)), "cycle edge");
        }
        reject(() -> planner.eligible(s, List.of()));
        reject(() -> planner.dfsTrace(s));
    }

    private static void ordering() {
        Curriculum c = fixture("AB");
        c.addPrerequisite(" a ", "b");
        GraphSnapshot s = c.snapshot();
        dag(s);
        equal(codes(planner.directPrerequisites(s, "B")), List.of("A"), "incoming");
        equal(codes(planner.dependencies(s).get("A")), List.of("B"), "outgoing");
        equal(codes(planner.eligible(s, List.of())), List.of("A"), "B blocked");
        c.removePrerequisite("A", "B");
        dag(c.snapshot());
        equal(planner.directPrerequisites(c.snapshot(), "B"), List.of(), "removed");
        equal(codes(planner.eligible(c.snapshot(), List.of())), List.of("A","B"), "B unblocked");
        System.out.println("T-C PASS | adding A->B blocked B, removal restored eligibility");
        GraphSnapshot chain = fixture("ABC", "AB", "BC").snapshot();
        dag(chain);
        equal(planner.dfsOrder(chain.graph()).getOrder(), List.of(0,1,2), "chain DFS");
        equal(planner.kahnOrder(chain.graph()).getOrder(), List.of(0,1,2), "chain Kahn");
        equal(codes(planner.directPrerequisites(chain,"C")), List.of("B"), "direct only");
        System.out.println("T-D PASS | A->B->C ordered ABC twice, C requires B directly");
        GraphSnapshot fork = fixture("ABCDE", "AC","BC","CD","CE").snapshot();
        dag(fork);
        Map<String,List<Course>> trace = planner.dfsTrace(fork);
        equal(codes(trace.get("Preorder")), List.of("A","C","E","D","B"), "pre");
        equal(codes(trace.get("Postorder")), List.of("E","D","C","A","B"), "post");
        equal(codes(trace.get("Reverse postorder")), List.of("B","A","C","D","E"), "reverse post");
        for (List<Integer> bad : List.of(List.of(2,0,1,3,4), List.of(0,1,2,3,3), List.of(0,1,2,3),
                List.of(0,1,2,3,5), List.of(-1,1,2,3,4))) {
            check(!planner.isValidOrder(fork.graph(),new OrderResult(true,bad)), "reject " + bad);
        }
        System.out.println("T-E PASS | A,B->C->D,E trace verified, 5 invalid orders rejected");
        GraphSnapshot split = fixture("ABCDE","AB","CD").snapshot();
        dag(split);
        equal(planner.dependencies(split).get("E"), List.of(), "E isolated");
        equal(codes(planner.eligible(split,List.of())), List.of("A","C","E"), "E eligible");
        System.out.println("T-F PASS | AB and CD disconnected, isolated E visible and eligible");
    }

    private static void boundaries() {
        Curriculum c = fixture("ABCZ","AB","BC","CA");
        GraphSnapshot s = c.snapshot();
        cycle(s,"A","B","C");
        equal(codes(planner.directPrerequisites(s,"A")), List.of("C"), "cyclic view");
        System.out.println("T-G PASS | closed ABC cycle excludes Z, no partial result or eligibility");
        cycle(fixture("ABD","AB","BA","BD").snapshot(),"A","B");
        System.out.println("T-H PASS | downstream D excluded from AB cycle");
        GraphSnapshot empty = new Curriculum().snapshot();
        dag(empty);
        equal(planner.eligible(empty,List.of()),List.of(),"empty eligibility");
        equal(planner.dependencies(empty),Map.of(),"empty view");
        for (String letters : List.of("A","ABC")) {
            GraphSnapshot isolated = fixture(letters).snapshot();
            dag(isolated);
            equal(planner.directPrerequisites(isolated,"A"), List.of(), "no incoming edges");
            equal(planner.eligible(isolated,List.of()).size(),letters.length(),"all available");
        }
        System.out.println("T-I PASS | empty, singleton and edgeless DAGs");
        GraphSnapshot join = fixture("ABC","AC","BC").snapshot();
        equal(codes(planner.eligible(join,List.of())), List.of("A","B"), "none done");
        equal(codes(planner.eligible(join,List.of("A"))), List.of("B"), "one done");
        equal(codes(planner.eligible(join,List.of("A","a"," b "))), List.of("C"), "both done");
        equal(planner.eligible(join,List.of("A","B","C")), List.of(), "finished");
        equal(codes(planner.eligible(join,List.of("C"))),List.of("A","B"),"reported facts");
        reject(() -> planner.eligible(join,List.of("X")));
        reject(() -> planner.directPrerequisites(join,"X"));
        System.out.println("T-J/K PASS | eligibility AB, B, C, empty, AB and unknown queries rejected");
        c.removePrerequisite("C","A");
        GraphSnapshot repaired = c.snapshot();
        dag(repaired);
        dag(repaired);
        equal(repaired.graph().indegree(1),1,"indegree unchanged");
        cycle(s,"A","B","C");
        c.removeCourse("B");
        equal(c.snapshot().indexOf("C"),1,"reindex");
        dag(c.snapshot());
        Curriculum deep = new Curriculum();
        for (int i=0; i<500; i++) {
            deep.addCourse("N"+i, "Node "+i);
            if (i>0) deep.addPrerequisite("N"+(i-1), "N"+i);
        }
        dag(deep.snapshot());
        deep.addPrerequisite("N499", "N0");
        GraphSnapshot loop = deep.snapshot();
        check(!planner.dfsOrder(loop.graph()).hasOrder() && !planner.kahnOrder(loop.graph()).hasOrder(),
                "500-course loop");
        equal(planner.findCycle(loop).size(),501,"deep cycle closure");
        System.out.println("T-L PASS | repair, repeated sorts, remapping, 500-course chain and loop");
    }

    private static void dataset() throws IOException {
        Path primary = Path.of("data/primary");
        Path temp = Files.createTempDirectory("planner-");
        Path courses = temp.resolve("courses.tsv");
        Path pairs = temp.resolve("prerequisites.tsv");
        try {
            for (int run=0; run<2; run++) {
                Curriculum generated = DatasetTools.generate(25,40,20261252L);
                DatasetTools.write(generated,temp);
                for (Path file : List.of(courses,pairs)) {
                    equal(Files.mismatch(file,primary.resolve(file.getFileName())), -1L, "exact TSV match");
                }
            }
            Curriculum current = DatasetTools.loadPrimary(temp);
            GraphSnapshot s = current.snapshot();
            dag(s);
            equal(s.vertexCount(),25,"primary V");
            equal(s.edgeCount(),40,"primary E");
            for (int i=0; i<25; i++) equal(s.indexOf(s.courseAt(i).getCode()),i,"roundtrip");
            Set<String> unique = new HashSet<>();
            for (Prerequisite pair : current.pairs()) {
                int a = s.indexOf(pair.getPrerequisiteCode());
                int b = s.indexOf(pair.getDependentCode());
                check(a/5 < b/5 && unique.add(a+"-"+b),"unique forward pair");
            }
            equal(Files.readAllLines(pairs).subList(1,5),
                    List.of("C001\tC006","C002\tC006","C006\tC011","C006\tC012"),"motif");
            reject(() -> DatasetTools.generate(25,41,1));
            reject(() -> DatasetTools.generate(30,48,1));
            Curriculum original = current;
            String good = "code\ttitle\nA\tAlpha\nB\tBeta\n";
            String header = "prerequisiteCode\tdependentCode\n";
            String[][] invalid = {
                {"wrong\n",header}, {good+"\n",header}, {good+"C\tX\tY\n",header},
                {good+"?\tX\n",header}, {good+"a\tX\n",header}, {good+"C\t \n",header},
                {good,header+"A\tX\n"}, {good,header+"A\tA\n"}, {good,header+"A\tB\na\tb\n"},
                {good,"bad header\n"}, {good,header+"A\n"}
            };
            for (String[] input : invalid) {
                Files.writeString(courses,input[0]);
                Files.writeString(pairs,input[1]);
                try {
                    current = DatasetTools.load(temp);
                    throw new AssertionError("invalid file accepted");
                } catch (IOException expected) {
                    check(expected.getMessage().matches(".*\\.tsv:[0-9]+:.*"),"file and line");
                }
                check(current == original, "preserve session");
            }
            Files.writeString(pairs,header);
            try {
                DatasetTools.loadPrimary(temp);
                throw new AssertionError("truncated primary accepted");
            } catch (IOException expected) {
                check(expected.getMessage().contains("25 courses"),"size error");
            }
            System.out.println("T-A/K PASS | 25/40 DAG, two byte matches, 11 malformed loads and truncation rejected");
        } finally {
            Files.deleteIfExists(courses);
            Files.deleteIfExists(pairs);
            Files.delete(temp);
        }
    }

    public static void main(String[] args) throws Exception {
        edits();
        invalid();
        ordering();
        boundaries();
        dataset();
        System.out.println("PASS | " + checks + " explicit checks");
    }
}
