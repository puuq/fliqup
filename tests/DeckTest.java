package com.quupstudios.fliqup;

import java.util.Arrays;

public class DeckTest {
    public static void main(String[] args) {
        Deck d = new Deck();
        d.undo();
        d.photos.addAll(Arrays.asList("a", "b", "c"));
        d.swipe(true);
        d.swipe(false);
        assert d.pending.contains("b") && d.kept.contains("a");
        d.undo();
        assert d.current().equals("b") && d.pending.isEmpty();
        d.swipe(false);
        d.restore("b");
        assert d.pending.isEmpty() && d.kept.contains("b");
        d.undo();
        assert !d.kept.contains("b");
        d.swipe(false);
        d.swipe(false);
        d.swipe(true);
        assert d.current() == null && d.pending.size() == 2;
        d.restore("b");
        assert d.pending.size()==1 && d.pending.contains("c");
        assert d.kept.contains("a") && d.kept.contains("b");
        d.restore("b");
        assert d.pending.size()==1;
        d.restore("c");
        assert d.pending.isEmpty() && d.kept.size()==3;
        assert d.current()==null;
        PreviewSize portrait = new PreviewSize(3000, 6000, 1000, 1800);
        assert portrait.width == 900 && portrait.height == 1800;
        PreviewSize landscape = new PreviewSize(6000, 3000, 1000, 1800);
        assert landscape.width == 1000 && landscape.height == 500;
        PreviewSize small = new PreviewSize(120, 180, 1000, 1800);
        assert small.width == 120 && small.height == 180;
        PreviewSize large = new PreviewSize(8000, 8000, 4096, 4096);
        assert large.width == 2000 && large.height == 2000;
        assert new PreviewSize(1, 60000, 400, 600).width == 1;
        System.out.println("Deck and preview size tests passed");
    }
}
