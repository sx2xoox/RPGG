package gg.resona.core.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/** Immutable weighted random table. */
public final class Weighted<T> {

    private final List<T> items;
    private final double[] cumulative;
    private final double total;

    private Weighted(List<T> items, double[] cumulative, double total) {
        this.items = items;
        this.cumulative = cumulative;
        this.total = total;
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public List<T> items() {
        return items;
    }

    public double total() {
        return total;
    }

    public T pick(RandomGenerator rng) {
        if (items.isEmpty()) return null;
        double r = rng.nextDouble() * total;
        int lo = 0, hi = cumulative.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (cumulative[mid] > r) hi = mid;
            else lo = mid + 1;
        }
        return items.get(lo);
    }

    public static final class Builder<T> {
        private final List<T> items = new ArrayList<>();
        private final List<Double> weights = new ArrayList<>();

        public Builder<T> add(T item, double weight) {
            if (weight > 0) {
                items.add(item);
                weights.add(weight);
            }
            return this;
        }

        public Weighted<T> build() {
            double[] cum = new double[items.size()];
            double t = 0;
            for (int i = 0; i < items.size(); i++) {
                t += weights.get(i);
                cum[i] = t;
            }
            return new Weighted<>(Collections.unmodifiableList(new ArrayList<>(items)), cum, t);
        }
    }
}
