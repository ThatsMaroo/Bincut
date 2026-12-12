package com.bincut.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Scores one-second audio buckets. No decoding or Android dependencies here. */
final class HighlightRanker {
    static final class Pick {
        final int start;
        final double score;
        Pick(int start, double score) { this.start = start; this.score = score; }
    }

    private static double[] contrast(List<Double> input, int n, double floor) {
        double[] values = new double[n], result = new double[n], window = new double[31];
        for (int i = 0; i < Math.min(n, input.size()); i++) {
            double v = input.get(i);
            if (Double.isFinite(v)) values[i] = Math.max(0, v);
        }
        for (int i = 0; i < n; i++) {
            int from = Math.max(0, i - 15), size = Math.min(n, i + 16) - from;
            System.arraycopy(values, from, window, 0, size);
            Arrays.sort(window, 0, size);
            double base = window[size / 2];
            double rise = Math.max(0, values[i] - base);
            // Cap very loud transients and retain some evidence for steady speech.
            result[i] = .85 * rise / (rise + base + floor)
                      + .15 * values[i] / (values[i] + 3 * floor);
        }
        return result;
    }

    static List<Pick> rank(List<Double> audio, List<Double> speech, int n, int length,
                           int count, boolean sound, boolean voice) {
        List<Pick> picks = new ArrayList<>();
        if (n <= 0 || length <= 0 || count <= 0) return picks;
        int len = Math.min(n, length), last = n - len;
        int target = Math.min(count, n / len);
        boolean hasVoice = voice && speech.stream().anyMatch(v -> v >= .015 && Double.isFinite(v));
        double[] a = sound ? contrast(audio, n, .006) : new double[n];
        double[] v = hasVoice ? contrast(speech, n, .025) : new double[n];
        double[] signal = new double[n];
        for (int i = 0; i < n; i++) {
            signal[i] = sound && hasVoice ? .35 * a[i] + .65 * v[i] : a[i] + v[i];
        }
        List<Pick> events = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double prev = i > 0 ? signal[i-1] : 0;
            double next = i+1 < n ? signal[i+1] : 0;
            double score = .25 * signal[i] + .45 * Math.min(signal[i], Math.max(prev, next))
                         + .30 * (prev + signal[i] + next) / 3;
            // Leave room for the setup and the reaction, including events at file boundaries.
            events.add(new Pick(Math.max(0, Math.min(last, i - (int)(len * .55))), score));
        }
        events.sort(Comparator.comparingDouble((Pick p) -> p.score).reversed());
        double best = events.get(0).score;
        boolean[] used = new boolean[last + 1];
        for (int gap : new int[]{len + Math.min(12, len / 2), len}) {
            for (Pick p : events) {
                if (p.score < Math.max(.16, best * .4)) break;
                if (used[p.start]) continue;
                boolean ok = true;
                for (Pick q : picks) if (Math.abs(p.start - q.start) < gap) ok = false;
                if (ok) {
                    picks.add(p);
                    used[p.start] = true;
                    if (picks.size() == target) break;
                }
            }
            if (picks.size() == target) break;
        }
        // Fill quiet recordings evenly, preserving stronger picks. Never overlap.
        for (int i = 0; i < target && picks.size() < target; i++) {
            int start = target == 1 ? last / 2 : (int)Math.round((double)i * last / (target - 1));
            boolean free = true;
            for (Pick q : picks) if (Math.abs(start - q.start) < len) free = false;
            if (free) picks.add(new Pick(start, 0));
        }
        picks.sort(Comparator.comparingDouble((Pick p) -> p.score).reversed());
        return picks;
    }
}
