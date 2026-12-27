package courseplanner;

import java.util.List;

/** An empty DAG has a valid empty order. A cycle has no order. */
public final class OrderResult {
    private final boolean hasOrder;
    private final List<Integer> order;

    OrderResult(boolean hasOrder, List<Integer> order) {
        this.hasOrder = hasOrder;
        this.order = hasOrder ? List.copyOf(order) : List.of();
    }

    public boolean hasOrder() { return hasOrder; }
    public List<Integer> getOrder() { return order; }
}
