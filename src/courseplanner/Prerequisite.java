package courseplanner;

/** The prerequisite must be completed before the dependent course. */
public final class Prerequisite {
    private final String prerequisiteCode;
    private final String dependentCode;

    public Prerequisite(String prerequisiteCode, String dependentCode) {
        this.prerequisiteCode = Course.normalize(prerequisiteCode);
        this.dependentCode = Course.normalize(dependentCode);
        if (this.prerequisiteCode.equals(this.dependentCode)) {
            throw new IllegalArgumentException("A course cannot require itself.");
        }
    }

    public String getPrerequisiteCode() { return prerequisiteCode; }
    public String getDependentCode() { return dependentCode; }
}
