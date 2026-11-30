package com.collabsync.backend.service;

import java.util.List;

/**
 * Fractional ordering for Kanban cards. A card dropped between neighbours takes the midpoint of
 * their positions, so a move updates one row instead of renumbering the whole column.
 */
public final class PositionCalculator {

    static final double STEP = 1024.0;
    /** Below this gap doubles lose precision; the column is renumbered instead. */
    static final double MIN_GAP = 1e-6;

    private PositionCalculator() {
    }

    /**
     * @param column positions of the other cards in the target column, ascending
     * @param index  target slot, clamped to [0, column.size()]
     * @return the new position, or {@code NaN} when the neighbours are too close and the column
     * must be rebalanced first
     */
    public static double positionAt(List<Double> column, int index) {
        int slot = Math.max(0, Math.min(index, column.size()));
        if (column.isEmpty()) {
            return STEP;
        }
        if (slot == 0) {
            return column.getFirst() - STEP;
        }
        if (slot == column.size()) {
            return column.getLast() + STEP;
        }
        double before = column.get(slot - 1);
        double after = column.get(slot);
        if (after - before < MIN_GAP) {
            return Double.NaN;
        }
        return before + (after - before) / 2;
    }

    /** Position of the card at {@code rank} (0-based) after renumbering a column. */
    public static double rebalancedPosition(int rank) {
        return (rank + 1) * STEP;
    }
}
