package com.bincut.app;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HighlightRankerTest {
    private List<Double> track(int n) { return new ArrayList<>(Collections.nCopies(n, .01)); }
    private void burst(List<Double> x, int start, int end, double level) {
        Collections.fill(x.subList(start, end), level);
    }
    @Test public void sustainedReactionBeatsLoudBedAndClick() {
        List<Double> x = track(150);
        burst(x, 0, 50, .65);
        x.set(75, 1.);
        burst(x, 112, 116, .15);
        int start = HighlightRanker.rank(x, track(150), 150, 15, 1, true, false).get(0).start;
        assertTrue(start <= 109 && start + 15 >= 119);
    }
    @Test public void voicePriorityAndSoundBothMatter() {
        List<Double> x = track(180), v = track(180);
        burst(x, 30, 35, .7);
        burst(v, 75, 80, .5);
        burst(v, 130, 135, .5);
        burst(x, 130, 135, .18);
        assertTrue(HighlightRanker.rank(x,v,180,15,1,true,false).get(0).start < 40);
        assertTrue(HighlightRanker.rank(x,v,180,15,1,true,true).get(0).start > 110);
        assertTrue(HighlightRanker.rank(x,v,180,15,1,false,true).get(0).start < 80);
    }
    @Test public void quietHourIsDistributed() {
        List<HighlightRanker.Pick> p = HighlightRanker.rank(track(3600),track(3600),3600,10,20,true,true);
        assertEquals(20,p.size());
        assertEquals(0,p.get(0).start);
        assertEquals(3590,p.get(19).start);
    }
    @Test public void includesEndWithoutOverlap() {
        List<Double> x = track(107);
        burst(x,103,107,.4);
        burst(x,1,4,.35);
        List<HighlightRanker.Pick> p = HighlightRanker.rank(x,track(107),107,15,5,true,false);
        assertEquals(92,p.get(0).start);
        assertEquals(5,p.size());
        for (HighlightRanker.Pick a : p) for (HighlightRanker.Pick b : p)
            if (a != b) assertTrue(Math.abs(a.start-b.start)>=15);
    }
    @Test public void shortClipAndMissingAudio() {
        List<Double> empty = Collections.emptyList();
        assertEquals(0,HighlightRanker.rank(empty,empty,6,15,5,true,true).get(0).start);
    }
    @Test public void middlePeakCannotBlockRequestedCount() {
        List<Double> x = track(30);
        burst(x, 12, 18, .8);
        List<HighlightRanker.Pick> picks = HighlightRanker.rank(x, null, 30, 15, 2, true, true);
        assertEquals(2, picks.size());
        assertEquals(15, Math.abs(picks.get(0).start - picks.get(1).start));
    }
    @Test public void nullAndInvalidSamplesAreTreatedAsSilence() {
        List<Double> x = Arrays.asList(null, Double.NaN, Double.POSITIVE_INFINITY, -1.0);
        assertEquals(2, HighlightRanker.rank(x, null, 4, 2, 2, true, true).size());
    }
}
