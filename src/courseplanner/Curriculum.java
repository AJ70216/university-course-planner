package courseplanner;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** All edits use course codes. Vertex numbers belong only to a snapshot. */
public final class Curriculum {
    private final LinkedHashMap<String, Course> courses = new LinkedHashMap<>();
    private ArrayList<Prerequisite> prerequisites = new ArrayList<>();

    public void addCourse(String code, String title) {
        Course course = new Course(code, title);
        if (courses.putIfAbsent(course.getCode(), course) != null) {
            throw new IllegalArgumentException("Duplicate course: " + course.getCode());
        }
    }

    Course getCourse(String code) { return courses.get(knownCode(code)); }

    private String knownCode(String input) {
        String code = Course.normalize(input);
        if (!courses.containsKey(code)) throw new IllegalArgumentException("Unknown course: " + code);
        return code;
    }

    public void removeCourse(String input) {
        String code = knownCode(input);
        ArrayList<Prerequisite> kept = new ArrayList<>();
        for (Prerequisite edge : prerequisites) {
            if (!edge.getPrerequisiteCode().equals(code) && !edge.getDependentCode().equals(code)) {
                kept.add(edge);
            }
        }
        prerequisites = kept;
        courses.remove(code);
    }

    private int findPair(Prerequisite pair) {
        for (int i = 0; i < prerequisites.size(); i++) {
            Prerequisite edge = prerequisites.get(i);
            if (edge.getPrerequisiteCode().equals(pair.getPrerequisiteCode())
                    && edge.getDependentCode().equals(pair.getDependentCode())) return i;
        }
        return -1;
    }

    public void addPrerequisite(String from, String to) {
        Prerequisite pair = new Prerequisite(knownCode(from), knownCode(to));
        if (findPair(pair) >= 0) throw new IllegalArgumentException("Duplicate prerequisite.");
        prerequisites.add(pair);
    }

    public void removePrerequisite(String from, String to) {
        int index = findPair(new Prerequisite(knownCode(from), knownCode(to)));
        if (index < 0) throw new IllegalArgumentException("No such prerequisite.");
        prerequisites.remove(index);
    }

    public int courseCount() { return courses.size(); }
    public int edgeCount() { return prerequisites.size(); }
    List<Course> courses() { return List.copyOf(courses.values()); }
    List<Prerequisite> pairs() { return List.copyOf(prerequisites); }

    public GraphSnapshot snapshot() {
        return new GraphSnapshot(courses(), prerequisites);
    }
}
