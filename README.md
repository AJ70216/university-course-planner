# University Course Planner

**Project 04 · Data Structures · IBU · 2026/27 · Anesa Jakupi**

[Individual GitHub repository](https://github.com/AJ70216/university-course-planner) · [Technical report](report/Technical_Report.pdf)

The console models one simulated curriculum. An edge A → B means A is required before B. Run the application from the directory containing this README so it can find the data. All changes last until exit or confirmed reload.

## Start here

Install a full JDK 17 or later with both `java` and `javac` on PATH. Extract the entire project first. The Princeton JAR is included. No IDE, build tool or network connection is required to run.

| Platform | Run tests | Start planner |
|---|---|---|
| Windows PowerShell | `.\run.cmd test` | `.\run.cmd` |
| Linux or macOS | `sh run.sh test` | `sh run.sh` |

Both launchers compile first. If compilation fails, check `java -version` and `javac -version`. The Linux build used OpenJDK 21.0.13.1 with Java 17 release targeting. The resulting classes passed on Java 21 and Temurin 17.0.21.1. Anesa ran the Windows launcher, tests and menu on Temurin 25.0.4.1. The unchanged Java sources also passed the Linux regression run on OpenJDK 21.0.13.1. macOS remains untested.

### Manual build and reproduction

Use these commands from the project root in PowerShell. On Linux or macOS replace the semicolon in each quoted runtime classpath with a colon. Use a fresh extraction for a clean build.

```powershell
javac --release 17 -encoding UTF-8 -Xlint:all -Werror -cp lib/algs4.jar -d build/classes "@sources.txt"
java -cp "build/classes;lib/algs4.jar" courseplanner.PlannerTests
java -cp "build/classes;lib/algs4.jar" courseplanner.Main
```

After compiling, run these optional commands to make new copies of the primary dataset and measurements. The output directories keep the submitted evidence intact.

```powershell
java -cp "build/classes;lib/algs4.jar" courseplanner.DatasetTools build/regenerated
java -cp "build/classes;lib/algs4.jar" courseplanner.Benchmark build/new-benchmark
javac --release 17 -encoding UTF-8 -cp lib/algs4.jar -d build/probe results/VerifyAlgs4.java
java -cp "build/probe;lib/algs4.jar" VerifyAlgs4
```

In IntelliJ, choose a JDK 17+ project SDK, mark src and tests as source and test roots, add lib/algs4.jar as a module library and use the project root as the working directory. The main classes are courseplanner.Main and courseplanner.PlannerTests.

## Quick demonstration

1. Use option 6 with C006. Its three direct prerequisites are C001, C002 and C003.
2. Choose 9 and enter `C001 C002 C003`. Data Structures becomes eligible. Blank input means no completions. Repeated codes count once and an unknown code is rejected.
3. Choose 7 to compare the two validated orders. Option 11 shows the three DFS traversals.
4. Choose 4 and enter C006 followed by C001. Options 7 and 8 now identify a circular dependency. Eligibility is blocked until the curriculum is repaired.
5. Choose 5 with C006 and C001 in the same order. Choose 7 again. Option 12 measures four generated graphs without changing the session. Choose 0 to exit.

Use 1–3 to list, add and remove courses. Deletion removes incoming and outgoing links. Option 10 lists all direct dependents including empty lists. Option 13 reloads the primary files only after confirmation and validation. Startup errors allow an empty session. Codes accept 1–20 ASCII letters, digits and hyphens with a letter or digit first. Titles must be nonblank and free of tabs and line breaks.

## Design and attribution

Curriculum owns the course map and directed pairs. Each GraphSnapshot rebuilds contiguous vertex IDs in insertion order. This avoids stale indices after course deletion. The extra graph build takes expected O(V + E) time and O(V + E) space. Codes are stable across rebuilds. Eligibility treats reported completions as facts and checks only direct prerequisites.

[Princeton Algorithms, 4th edition](https://algs4.cs.princeton.edu/code/) by Robert Sedgewick and Kevin Wayne supplies Digraph, Topological, DirectedCycle, DepthFirstOrder, SeparateChainingHashST (the HashST role) and Queue. The [official JAR](https://algs4.cs.princeton.edu/code/algs4.jar) is unmodified and contains source and COPYING. See [license](lib/COPYING.txt) and [dependency check](results/dependency.txt). Its SHA-256 is `034569aa0b12fc5480127f4803b50fda34d71caea3da476b1a4f2a9bb29e2176`.

CoursePlanner.kahnOrder contains the application’s AI-generated queue and indegree logic and never calls TopologicalX. Princeton Topological uses DirectedCycle followed by DFS reverse postorder on a DAG. Kahn detects failure when the ready queue empties before all vertices are emitted. A separate cycle search identifies actual members. Both methods take O(V + E) time and O(V) extra space. The validator checks membership and every edge independently.

**Assistance disclosure.** Anesa Jakupi selected the project, approved the design, ran the Windows tests and manual checks, and set up the individual GitHub repository. OpenAI ChatGPT/Codex generated the Java implementation, including the Kahn method, the generator, tests and supporting materials. It also assisted with review, Linux execution, evidence preparation and drafting the README and technical report. The timings are measured observations. The independent student implementation of Kahn’s algorithm remains outstanding. No claim of independent authorship is made for the generated material.

## Data and tests

The data is synthetic. The two UTF-8 TSV files in data/primary use LF and mandatory headers. For V courses the generator uses five equal levels and java.util.Random seeded with 20261227 + V. It inserts a fixed two-input, two-output pattern through the first course of level 2 (counting from 1). It then draws ordered pairs, keeping only unique edges from a lower to a higher level until E is reached. The maximum path length is four edges. The primary instance has 25 courses and 40 edges. These sample dependencies carry no university policy.

PlannerTests checks T-A through T-M, the recorded results and a new benchmark under build/benchmark. A failed check terminates with an error. The harness also compares all 4,096 four-vertex digraphs without self-loops against a transitive closure calculation, including every completion subset for each DAG. Run the harness with the original data and evidence present. To replay the menu separately in a POSIX shell after compilation use

```sh
java -cp build/classes:lib/algs4.jar courseplanner.Main < tests/demo.in
```

- [Test output](results/tests.txt) and [Java 17 run](results/java17.txt)
- [All menu choices](results/demo.txt) and [invalid file, failed reload and EOF](results/reload.txt)
- [Raw observations](results/benchmark/raw.csv), [summary](results/benchmark/summary.csv), [setup times](results/benchmark/setup.csv) and [environment](results/benchmark/environment.txt)

## Observed execution times

Each method receives the same graph, 20 warmups and 30 measured calls per size. The first method alternates by pair. System.nanoTime covers the sort and construction of OrderResult. Graph generation, mapping, display, diagnostic paths and independent validation are outside this interval.

![Median sort time in microseconds by curriculum size](results/benchmark/timings.png)

The archived comparison in results/benchmark comes from the standalone Benchmark command above. Both algorithms returned valid orders in every measured trial. The earlier results/demo.txt transcript includes a separate menu benchmark. Use only the standalone run for the report table and chart. The [interactive regression transcript](results/interactive.txt) records the later cycle and repair checks.

| Courses | Edges | DFS median (µs) | Kahn median (µs) |
|---:|---:|---:|---:|
| 25 | 40 | 25.644 | 19.509 |
| 100 | 160 | 69.445 | 43.746 |
| 500 | 800 | 88.153 | 50.677 |
| 1000 | 1600 | 202.411 | 147.118 |

Kahn had the lower median at all four sizes in this run. DFS includes a separate cycle traversal. At 500 courses a Kahn call took 568.197 µs against a median of 50.677 µs. All observations are retained. Scheduling, compilation and allocation can affect measurements. Only one shallow graph per size was used. Recursive DFS may exhaust the stack on much deeper inputs.
