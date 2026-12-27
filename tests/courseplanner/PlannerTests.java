package courseplanner;

import java.util.*;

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

    public static void main(String[] args) throws Exception {
        edits();
        invalid();
        System.out.println("PASS | " + checks + " explicit checks");
    }
}
