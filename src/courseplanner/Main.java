package courseplanner;

import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Collectors;

public final class Main {
    private static final Path PRIMARY = Path.of("data", "primary");
    private final Scanner input = new Scanner(System.in);
    private final CoursePlanner planner = new CoursePlanner();
    private Curriculum curriculum = new Curriculum();

    public static void main(String[] args) {
        new Main().run();
    }

    private String ask(String prompt) throws EOFException {
        System.out.print(prompt + " ");
        if (!input.hasNextLine()) throw new EOFException();
        return input.nextLine();
    }

    private boolean confirm(String question) throws EOFException {
        String answer = ask(question + " [y/N]").strip();
        if (answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes")) return true;
        System.out.println("Cancelled. No changes.");
        return false;
    }

    private void counts() {
        System.out.printf("%d courses, %d prerequisites.%n", curriculum.courseCount(), curriculum.edgeCount());
    }

    private void load() throws IOException {
        curriculum = DatasetTools.loadPrimary(PRIMARY);
        System.out.println("Loaded simulated primary curriculum.");
        counts();
    }

    private static String path(List<Course> courses) {
        if (courses.isEmpty()) return "(empty)";
        return courses.stream().map(Course::toString).collect(Collectors.joining(" -> "));
    }

    private static void list(String heading, List<Course> courses) {
        System.out.println(heading + " (" + courses.size() + ")");
        if (courses.isEmpty()) System.out.println("None.");
        else courses.forEach(System.out::println);
    }

    private void editPair(boolean add) throws EOFException {
        System.out.println("A -> B means complete A before B.");
        String from = ask("Prerequisite code (A):");
        String to = ask("Dependent code (B):");
        if (add) {
            curriculum.addPrerequisite(from, to);
            System.out.println("Prerequisite added.");
            List<Course> cycle = planner.findCycle(curriculum.snapshot());
            if (!cycle.isEmpty()) System.out.println("Warning! Circular prerequisites: " + path(cycle));
        } else {
            curriculum.removePrerequisite(from, to);
            System.out.println("Prerequisite removed.");
        }
        counts();
    }

    private void compare() {
        GraphSnapshot s = curriculum.snapshot();
        OrderResult dfs = planner.dfsOrder(s.graph());
        OrderResult kahn = planner.kahnOrder(s.graph());
        if (dfs.hasOrder() != kahn.hasOrder()) throw new IllegalStateException("Sorting methods disagree.");
        if (!dfs.hasOrder()) {
            List<Course> cycle = planner.findCycle(s);
            if (cycle.isEmpty()) throw new IllegalStateException("No cycle found to explain failure.");
            System.out.println("DFS: no order. Kahn: no order.");
            System.out.println("Circular prerequisites: " + path(cycle));
            return;
        }
        if (!planner.isValidOrder(s.graph(), dfs) || !planner.isValidOrder(s.graph(), kahn)) {
            throw new IllegalStateException("Order validation failed.");
        }
        System.out.println("DFS (valid): " + path(planner.labels(s,dfs.getOrder())));
        System.out.println("Kahn (valid): " + path(planner.labels(s,kahn.getOrder())));
        System.out.println("Both sequences satisfy every prerequisite. Consecutive courses need not share an edge.");
    }

    private void dispatch(String choice) throws IOException {
        switch (choice) {
            case "1" -> list("Courses", curriculum.courses());
            case "2" -> {
                curriculum.addCourse(ask("New code:"), ask("Course title:"));
                System.out.println("Course added.");
                counts();
            }
            case "3" -> {
                String code = ask("Remove code:");
                Course course = curriculum.getCourse(code);
                if (confirm("Remove " + course + " and all incident prerequisites?")) {
                    curriculum.removeCourse(code);
                    System.out.println("Course removed.");
                    counts();
                }
            }
            case "4", "5" -> editPair(choice.equals("4"));
            case "6" -> list("Direct prerequisites", planner.directPrerequisites(curriculum.snapshot(), ask("Course code:")));
            case "7" -> compare();
            case "8" -> {
                List<Course> cycle = planner.findCycle(curriculum.snapshot());
                System.out.println(cycle.isEmpty() ? "No circular prerequisites." : "Cycle: " + path(cycle));
            }
            case "9" -> {
                String line = ask("Completed codes separated by spaces (blank for none):").strip();
                List<String> completed = line.isEmpty() ? List.of() : Arrays.asList(line.split("\\s+"));
                list("Eligible courses", planner.eligible(curriculum.snapshot(), completed));
            }
            case "10" -> {
                GraphSnapshot s = curriculum.snapshot();
                System.out.println("Prerequisite -> direct dependents");
                if (s.vertexCount() == 0) System.out.println("No courses.");
                planner.dependencies(s).forEach((code, children) ->
                        System.out.println(s.courseAt(s.indexOf(code)) + " -> " +
                                (children.isEmpty() ? "none" : children)));
            }
            case "11" -> planner.dfsTrace(curriculum.snapshot()).forEach((key,value) ->
                    System.out.println(key + ": " + path(value)));
            case "12" -> Benchmark.runScaling(Path.of("build", "benchmark", "raw.csv"));
            case "13" -> {
                if (confirm("Discard session edits and reload primary data?")) load();
            }
            default -> System.out.println("Invalid option. Choose a listed number.");
        }
    }

    public void run() {
        System.out.println("UNIVERSITY COURSE PLANNER | Session edits expire on exit or reload.");
        try {
            load();
        } catch (IOException ex) {
            System.out.println("Load failed: " + ex.getMessage() + ". Starting empty. Retry with 13.");
        }
        while (true) {
            System.out.print("""

                    1 List courses       2 Add course       3 Remove course
                    4 Add prerequisite   5 Remove link      6 Direct prerequisites
                    7 Compare orders     8 Find cycle       9 Eligible courses
                    10 Dependencies     11 DFS trace       12 Benchmark
                    13 Reload primary
                    0 Exit
                    """);
            try {
                String choice = ask("Choice:").strip();
                if (choice.equals("0")) break;
                dispatch(choice);
            } catch (EOFException end) {
                System.out.println("End of input.");
                break;
            } catch (IllegalArgumentException | IOException ex) {
                System.out.println("Error: " + ex.getMessage());
            }
        }
        System.out.println("Session ended. Edits were not saved.");
    }
}
