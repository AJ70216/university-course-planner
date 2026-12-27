package courseplanner;

import edu.princeton.cs.algs4.Digraph;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Paired timings on the same graph. File I/O and validation stay outside the timer. */
public final class Benchmark {
    private static final int WARMUPS = 20;
    private static final int TRIALS = 30;
    private static final String[] NAMES = {"DFS", "Kahn"};

    private Benchmark() {}

    private static String environment() {
        String cpu = System.getenv("PROCESSOR_IDENTIFIER");
        Path info = Path.of("/proc/cpuinfo");
        if (cpu == null && Files.isReadable(info)) {
            try (var lines = Files.lines(info)) {
                cpu = lines.filter(line -> line.startsWith("model name"))
                        .map(line -> line.substring(line.indexOf(':') + 1).strip()).findFirst().orElse(null);
            } catch (IOException unavailable) {
                cpu = "CPU information unreadable";
            }
        }
        return "JVM: " + System.getProperty("java.vm.name") + " " + System.getProperty("java.runtime.version")
                + "\nOS: " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " " + System.getProperty("os.arch") + "\nCPU: " + (cpu == null ? "unreported" : cpu)
                + "\nLogical processors visible to JVM: " + Runtime.getRuntime().availableProcessors()
                + "\nPer algorithm per size: " + WARMUPS + " warmups, " + TRIALS + " measured calls."
                + "\nClock: System.nanoTime. One graph per size. Setup measured once separately.\n";
    }

    private static void measure(CoursePlanner planner, Digraph graph, long seed,
                                StringBuilder raw, StringBuilder summary) {
        long[][] times = new long[2][TRIALS];
        for (int pair = 0; pair < WARMUPS + TRIALS; pair++) {
            int trial = pair - WARMUPS;
            for (int position = 0; position < 2; position++) {
                int method = (pair + position) % 2;
                long start = System.nanoTime();
                OrderResult order = method == 0 ? planner.dfsOrder(graph) : planner.kahnOrder(graph);
                long elapsed = System.nanoTime() - start;
                boolean valid = planner.isValidOrder(graph, order);
                if (trial >= 0) {
                    times[method][trial] = elapsed;
                    raw.append(graph.V()).append(',').append(graph.E()).append(',').append(seed)
                       .append(',').append(trial + 1).append(',').append(position + 1).append(',')
                       .append(NAMES[method]).append(',').append(elapsed).append(',').append(valid).append('\n');
                }
                if (!valid) throw new IllegalStateException("Invalid " + NAMES[method]
                        + " order at V=" + graph.V() + ", pair " + (pair + 1));
            }
        }
        for (int method = 0; method < 2; method++) {
            long[] sample = times[method];
            Arrays.sort(sample);
            double median = (sample[TRIALS/2 - 1] + sample[TRIALS/2]) / 2.0;
            summary.append(graph.V()).append(',').append(graph.E()).append(',').append(seed)
                   .append(',').append(NAMES[method]).append(',').append(TRIALS).append(',')
                   .append(sample[0]).append(',').append(median).append(',').append(sample[TRIALS-1]).append('\n');
        }
    }

    public static void runScaling(Path outputFile) throws IOException {
        Path folder = outputFile.toAbsolutePath().getParent();
        Files.createDirectories(folder);
        CoursePlanner planner = new CoursePlanner();
        StringBuilder raw = new StringBuilder("V,E,seed,trial,position,algorithm,ns,valid\n");
        StringBuilder summary = new StringBuilder("V,E,seed,algorithm,n,min_ns,median_ns,max_ns\n");
        StringBuilder setup = new StringBuilder("V,E,seed,generation_ns,snapshot_ns\n");
        int[][] sizes = {{25,40}, {100,160}, {500,800}, {1000,1600}};
        for (int[] size : sizes) {
            long seed = DatasetTools.seedFor(size[0]);
            long start = System.nanoTime();
            Curriculum c = DatasetTools.generate(size[0],size[1],seed);
            long generated = System.nanoTime();
            GraphSnapshot snapshot = c.snapshot();
            long built = System.nanoTime();
            Digraph graph = snapshot.graph();
            if (graph.V() != size[0] || graph.E() != size[1] || !planner.findCycle(snapshot).isEmpty()) {
                throw new IllegalStateException("Unexpected generated graph for V=" + size[0]);
            }
            setup.append(graph.V()).append(',').append(graph.E()).append(',').append(seed)
                 .append(',').append(generated - start).append(',').append(built - generated).append('\n');
            try {
                measure(planner,graph,seed,raw,summary);
            } catch (IllegalStateException failure) {
                Files.writeString(folder.resolve("failed.csv"), raw);
                throw failure;
            }
        }
        Files.writeString(outputFile, raw);
        Files.writeString(folder.resolve("summary.csv"),summary);
        Files.writeString(folder.resolve("setup.csv"),setup);
        Files.writeString(folder.resolve("environment.txt"),environment());
        System.out.print(summary);
        System.out.println("Validated 240 measured orders. Raw results: " + outputFile);
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Specify one output directory.");
        runScaling(Path.of(args[0], "raw.csv"));
    }
}
