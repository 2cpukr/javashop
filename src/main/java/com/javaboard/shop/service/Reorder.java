package com.javaboard.shop.service;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;

/** Moves one row of an ordered list (categories, carriers) one place up or down and numbers them all again from 1. */
final class Reorder {

    private Reorder() {
    }

    /** False when it is already first (up) or last (down), or not in the list. */
    static <T> boolean move(List<T> ordered, Long id, boolean up, Function<T, Long> idOf, ObjIntConsumer<T> placeAt) {
        var all = new ArrayList<>(ordered);
        var at = -1;
        for (int i = 0; i < all.size(); i++) {
            if (idOf.apply(all.get(i)).equals(id)) {
                at = i;
            }
        }
        var other = up ? at - 1 : at + 1;
        if (at < 0 || other < 0 || other >= all.size()) {
            return false;
        }
        all.add(other, all.remove(at));
        for (int i = 0; i < all.size(); i++) {
            placeAt.accept(all.get(i), i + 1);
        }
        return true;
    }
}
