package courseplanner;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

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

    private static void console() throws IOException {
        var originalIn = System.in;
        var originalOut = System.out;
        var buffer = new ByteArrayOutputStream();
        try (var script = Files.newInputStream(Path.of("tests/demo.in"));
             var capture = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            System.setIn(script);
            System.setOut(capture);
            Main.main(new String[0]);
        } finally {
            System.setIn(originalIn);
            System.setOut(originalOut);
        }
        String output = buffer.toString(StandardCharsets.UTF_8);
        int next = 0;
        for (String expected : List.of("25 courses, 40 prerequisites.", "Invalid option", "Courses (25)",
                "Course added.", "Duplicate course: LAB-1", "Prerequisite added.", "Direct prerequisites (1)",
                "Direct prerequisites (3)", "DFS (valid)", "Kahn (valid)", "No circular prerequisites.",
                "Eligible courses (7)", "Eligible courses (8)", "Unknown course: UNKNOWN", "direct dependents",
                "Preorder:", "Postorder:", "Reverse postorder:", "Warning! Circular prerequisites:",
                "DFS: no order. Kahn: no order.", "Cycle: C006", "Error: Circular prerequisites:",
                "Error: Circular prerequisites:", "Prerequisite removed.", "No circular prerequisites.",
                "DFS (valid)", "Kahn (valid)", "Cancelled.", "Course removed.", "25 courses, 40 prerequisites.",
                "Cancelled.", "Loaded simulated primary", "Validated 240 measured orders.",
                "Direct prerequisites (3)", "Session ended.")) {
            int at = output.indexOf(expected, next);
            check(at >= 0, "console expected " + expected + " after offset " + next);
            next = at + expected.length();
        }
        System.out.println("T-K/L console PASS | all menu choices and 35 ordered output checks");
    }

    private static void timingFiles(Path directory) throws IOException {
        List<String> rows = Files.readAllLines(directory.resolve("raw.csv"));
        List<String> summary = Files.readAllLines(directory.resolve("summary.csv"));
        equal(rows.size(),241,"raw rows and header");
        equal(summary.size(),9,"summary rows and header");
        int row = 1;
        int line = 1;
        for (int v : new int[]{25,100,500,1000}) {
            int e = v * 8 / 5;
            long seed = 20261227L + v;
            String prefix = v + "," + e + "," + seed + ",";
            long[][] samples = new long[2][30];
            for (int trial=1; trial<=30; trial++) {
                for (int position=1; position<=2; position++) {
                    int index = (trial + position) % 2;
                    String method = index == 0 ? "DFS" : "Kahn";
                    String record = rows.get(row++);
                    String[] parts = record.split(",");
                    long ns = Long.parseLong(parts[6]);
                    check(ns > 0 && record.equals(prefix + trial + "," + position + "," + method + "," + ns + ",true"),
                            "measurement " + record);
                    samples[index][trial-1] = ns;
                }
            }
            for (int index=0; index<2; index++) {
                String method = index == 0 ? "DFS" : "Kahn";
                long[] sorted = samples[index];
                Arrays.sort(sorted);
                double median = (sorted[14] + sorted[15])/2.0;
                equal(summary.get(line++), prefix + method + ",30," + sorted[0] + "," + median + "," + sorted[29],
                        "summary " + method);
            }
        }
        System.out.println("T-M PASS | " + directory + " | 240 raw rows, alternating pairs and 8 summaries");
    }

    // Independent oracle for all 2^12 directed graphs on A,B,C,D without self-loops.
    // Repeatedly extend known paths through each possible intermediate vertex.
    private static void exhaustive() {
        String[] names = {"A","B","C","D"};
        int dags = 0;
        for (int mask=0; mask<4096; mask++) {
            Curriculum c = fixture("ABCD");
            boolean[][] edge = new boolean[4][4];
            boolean[][] path = new boolean[4][4];
            int bit = 0;
            for (int a=0; a<4; a++) {
                for (int b=0; b<4; b++) {
                    if (a == b) continue;
                    if ((mask & (1 << bit)) != 0) {
                        edge[a][b] = path[a][b] = true;
                        c.addPrerequisite(names[a],names[b]);
                    }
                    bit++;
                }
            }
            for (int k=0; k<4; k++) {
                for (int a=0; a<4; a++) {
                    for (int b=0; b<4; b++) path[a][b] |= path[a][k] && path[k][b];
                }
            }
            boolean cyclic = false;
            for (int v=0; v<4; v++) cyclic |= path[v][v];
            GraphSnapshot s = c.snapshot();
            String label = "graph mask " + mask;
            for (OrderResult result : List.of(planner.dfsOrder(s.graph()), planner.kahnOrder(s.graph()))) {
                check(result.hasOrder() != cyclic, label);
                if (cyclic) check(result.getOrder().isEmpty(), label);
                else check(planner.isValidOrder(s.graph(),result),label);
            }
            List<Course> loop = planner.findCycle(s);
            if (cyclic) {
                check(loop.size() >= 3 && loop.get(0) == loop.get(loop.size()-1), label);
                for (int i=1; i<loop.size(); i++) {
                    int a = s.indexOf(loop.get(i-1).getCode());
                    int b = s.indexOf(loop.get(i).getCode());
                    check(edge[a][b], label);
                }
            } else {
                dags++;
                check(loop.isEmpty(),label);
                for (int subset=0; subset<16; subset++) {
                    List<String> done = new ArrayList<>();
                    List<String> expected = new ArrayList<>();
                    for (int i=0; i<4; i++) {
                        if ((subset & (1 << i)) != 0) done.add(names[i]);
                        else expected.add(names[i]);
                    }
                    for (int a=0; a<4; a++) {
                        if (done.contains(names[a])) continue;
                        for (int b=0; b<4; b++) if (edge[a][b]) expected.remove(names[b]);
                    }
                    equal(codes(planner.eligible(s,done)),expected,label + " completed " + done);
                }
            }
        }
        System.out.printf("Cross-check PASS | %d DAGs, %d cyclic graphs, %d eligibility sets%n",
                dags,4096-dags,16*dags);
    }

    public static void main(String[] args) throws Exception {
        edits();
        invalid();
        ordering();
        boundaries();
        dataset();
        console();
        timingFiles(Path.of("build/benchmark"));
        timingFiles(Path.of("results/benchmark"));
        exhaustive();
        System.out.println("PASS | " + checks + " explicit checks");
    }
}
