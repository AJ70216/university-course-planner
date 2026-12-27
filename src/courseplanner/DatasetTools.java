package courseplanner;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;

/** Simulated five-level curricula. Levels are used only during generation. */
public final class DatasetTools {
    private static final String COURSES = "code\ttitle";
    private static final String EDGES = "prerequisiteCode\tdependentCode";
    private static final List<String> TITLES = List.of(
            "Programming Fundamentals", "Discrete Mathematics", "Calculus I", "Digital Logic", "Academic Writing",
            "Data Structures", "Linear Algebra", "Computer Organization", "Probability", "Object-Oriented Programming",
            "Algorithms", "Database Systems", "Computer Networks", "Operating Systems", "Numerical Methods",
            "Machine Learning", "Software Engineering", "Embedded Systems", "Distributed Systems", "Data Visualization",
            "Robotics", "Cloud Computing", "Decision Support Systems", "Advanced Computing Lab", "Capstone Project");

    private DatasetTools() {}

    public static long seedFor(int vertices) { return 20261227L + vertices; }

    public static Curriculum generate(int vertices, int edges, long seed) {
        int expected = switch (vertices) {
            case 25 -> 40;
            case 100 -> 160;
            case 500 -> 800;
            case 1000 -> 1600;
            default -> -1;
        };
        if (expected < 0 || edges != expected) {
            throw new IllegalArgumentException("Supported V/E: 25/40, 100/160, 500/800, 1000/1600.");
        }
        Curriculum c = new Curriculum();
        String[] codes = new String[vertices];
        for (int i = 0; i < vertices; i++) {
            codes[i] = String.format(Locale.ROOT, "C%03d", i + 1);
            c.addCourse(codes[i], vertices == 25 ? TITLES.get(i) : "Simulated course " + (i + 1));
        }
        int width = vertices / 5;
        Set<Integer> used = new HashSet<>();
        int[][] motif = {{0, width}, {1, width}, {width, 2 * width}, {width, 2 * width + 1}};
        for (int[] pair : motif) {
            used.add(pair[0] * vertices + pair[1]);
            c.addPrerequisite(codes[pair[0]], codes[pair[1]]);
        }
        Random random = new Random(seed);
        while (c.edgeCount() < edges) {
            int from = random.nextInt(vertices);
            int to = random.nextInt(vertices);
            // Strictly increasing levels prohibit a return to the starting vertex.
            if (from / width < to / width && used.add(from * vertices + to)) {
                c.addPrerequisite(codes[from], codes[to]);
            }
        }
        return c;
    }

    public static void write(Curriculum c, Path directory) throws IOException {
        Files.createDirectories(directory);
        StringBuilder courses = new StringBuilder(COURSES).append('\n');
        for (Course course : c.courses()) {
            courses.append(course.getCode()).append('\t').append(course.getTitle()).append('\n');
        }
        StringBuilder edges = new StringBuilder(EDGES).append('\n');
        for (Prerequisite pair : c.pairs()) {
            edges.append(pair.getPrerequisiteCode()).append('\t').append(pair.getDependentCode()).append('\n');
        }
        Files.writeString(directory.resolve("courses.tsv"), courses);
        Files.writeString(directory.resolve("prerequisites.tsv"), edges);
    }

    private static void read(Path file, String header, BiConsumer<String,String> add) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            if (!header.equals(reader.readLine())) throw new IOException(file + ":1: expected " + header);
            int number = 1;
            String line;
            while ((line = reader.readLine()) != null) {
                number++;
                String[] fields = line.split("\t", -1);
                if (fields.length != 2) throw new IOException(file + ":" + number + ": expected two fields");
                try {
                    add.accept(fields[0], fields[1]);
                } catch (IllegalArgumentException ex) {
                    throw new IOException(file + ":" + number + ": " + ex.getMessage(), ex);
                }
            }
        }
    }

    public static Curriculum load(Path directory) throws IOException {
        Curriculum candidate = new Curriculum();
        read(directory.resolve("courses.tsv"), COURSES, candidate::addCourse);
        read(directory.resolve("prerequisites.tsv"), EDGES, candidate::addPrerequisite);
        return candidate;
    }

    public static Curriculum loadPrimary(Path directory) throws IOException {
        Curriculum c = load(directory);
        if (c.courseCount() != 25 || c.edgeCount() != 40) {
            throw new IOException(directory + " must contain 25 courses and 40 prerequisites.");
        }
        List<Course> cycle = new CoursePlanner().findCycle(c.snapshot());
        if (!cycle.isEmpty()) throw new IOException("Primary dataset contains a cycle: " + cycle);
        return c;
    }

    /** Regenerate the primary data into an explicitly selected directory. */
    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Specify one output directory.");
        Curriculum c = generate(25, 40, seedFor(25));
        write(c, Path.of(args[0]));
        System.out.println("Wrote simulated curriculum to " + args[0] + " (25 courses, 40 edges).");
    }
}
