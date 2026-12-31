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
        System.out.println("Deck tests passed");
    }
}
