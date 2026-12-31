package com.quupstudios.fliqup;

import java.util.*;

final class Deck {
    final List<String> photos = new ArrayList<>();
    final Set<String> kept = new HashSet<>();
    final Set<String> pending = new LinkedHashSet<>();
    int index;

    String current() {
        return index < photos.size() ? photos.get(index) : null;
    }

    void swipe(boolean keep) {
        if (current() == null) return;
        (keep ? kept : pending).add(current());
        index++;
    }

    void undo() {
        if (index == 0) return;
        index--;
        kept.remove(current());
        pending.remove(current());
    }

    void restore(String photo) {
        if (pending.remove(photo)) kept.add(photo);
    }
}
