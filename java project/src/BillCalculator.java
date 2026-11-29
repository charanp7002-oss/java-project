import java.util.*;

/** Billing logic: slab-wise energy charge + fixed charge + electricity duty. */
public class BillCalculator {

    static final double DUTY = 0.05; // 5% electricity duty

    /** Tariff for one connection type. Edit the numbers below to match your project. */
    static class Plan {
        final double fixed;
        final int[] limit;     // upper limit of each slab (Integer.MAX_VALUE = no limit)
        final double[] rate;   // rate per unit for each slab

        Plan(double fixed, int[] limit, double[] rate) {
            this.fixed = fixed;
            this.limit = limit;
            this.rate = rate;
        }
    }

    static final Map<String, Plan> PLANS = new HashMap<>();
    static {
        int max = Integer.MAX_VALUE;
        PLANS.put("domestic",   new Plan(50,  new int[]{100, 200, 300, max}, new double[]{3.5, 4.5, 6, 7.5}));
        PLANS.put("commercial", new Plan(150, new int[]{100, 300, max},      new double[]{6, 7.5, 9}));
        PLANS.put("industrial", new Plan(300, new int[]{500, max},           new double[]{8, 9.5}));
    }

    static Plan plan(String type) {
        Plan p = PLANS.get(type == null ? "" : type.toLowerCase());
        if (p == null) throw new IllegalArgumentException("Unknown connection type");
        return p;
    }

    /** Calculates the bill and returns it as a JSON string. */
    static String calculate(String type, int prev, int curr) {
        if (prev < 0 || curr < 0) throw new IllegalArgumentException("Readings cannot be negative");
        if (curr < prev) throw new IllegalArgumentException("Current reading must be greater than or equal to previous reading");

        Plan p = plan(type);
        int units = curr - prev;

        StringBuilder lines = new StringBuilder();
        double energy = 0;
        int used = 0;

        for (int i = 0; i < p.rate.length && units > used; i++) {
            int upper = Math.min(units, p.limit[i]);
            int slabUnits = upper - used;
            double amount = slabUnits * p.rate[i];
            if (lines.length() > 0) lines.append(",");
            lines.append(String.format(Locale.US,
                "{\"slab\":%d,\"units\":%d,\"rate\":%.2f,\"amount\":%.2f}", i + 1, slabUnits, p.rate[i], amount));
            energy += amount;
            used = upper;
        }

        double duty = (energy + p.fixed) * DUTY;
        double total = energy + p.fixed + duty;

        return String.format(Locale.US,
            "{\"units\":%d,\"lines\":[%s],\"energy\":%.2f,\"fixed\":%.2f,\"duty\":%.2f,\"dutyPercent\":%.0f,\"total\":%.2f}",
            units, lines, energy, p.fixed, duty, DUTY * 100, total);
    }

    /** Returns the tariff table for a connection type as JSON. */
    static String tariffJson(String type) {
        Plan p = plan(type);
        StringBuilder sb = new StringBuilder();
        int from = 1;
        for (int i = 0; i < p.rate.length; i++) {
            if (i > 0) sb.append(",");
            String to = p.limit[i] == Integer.MAX_VALUE ? "null" : String.valueOf(p.limit[i]);
            sb.append(String.format(Locale.US, "{\"from\":%d,\"to\":%s,\"rate\":%.2f}", from, to, p.rate[i]));
            from = p.limit[i] + 1;
        }
        return String.format(Locale.US, "{\"fixed\":%.2f,\"dutyPercent\":%.0f,\"slabs\":[%s]}", p.fixed, DUTY * 100, sb);
    }
}
