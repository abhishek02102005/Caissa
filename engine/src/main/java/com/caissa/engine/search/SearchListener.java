package com.caissa.engine.search;

/**
 * Receives one update after every completed iterative-deepening iteration.
 */
@FunctionalInterface
public interface SearchListener {
    SearchListener NONE = info -> { };

    void onInfo(SearchInfo info);
}
