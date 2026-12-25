// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A whole number between two others, chosen with a slider. */
public final class Level extends Option {
    private final int first;
    private final int least;
    private final int most;
    private final int step;
    private final String unit;
    private int value;

    public Level(String id, int first, int least, int most, int step, String unit) {
        super(id);
        this.first = first;
        this.least = least;
        this.most = most;
        this.step = step;
        this.unit = unit;
        value = first;
    }

    /** From 0 to 200 %, starting at the middle. */
    public static Level percent(String id) {
        return new Level(id, 100, 20, 200, 5, " %");
    }

    public int value() {
        return value;
    }

    /** For percentages: 1 is what it was the first time. */
    public float part() {
        return value / 100F;
    }

    public String text() {
        return value + unit;
    }

    /** Where it is between its ends, from 0 to 1. */
    public float place() {
        return (float) (value - least) / (most - least);
    }

    public void place(float next) {
        set(least + Math.round(Math.clamp(next, 0, 1) * (most - least) / step) * step);
    }

    public void move(int steps) {
        set(value + steps * step);
    }

    private void set(int next) {
        value = Math.clamp(next, least, most);
    }

    @Override
    public void reset() {
        value = first;
    }

    @Override
    public JsonElement save() {
        return new JsonPrimitive(value);
    }

    @Override
    public void load(JsonElement saved) {
        if (saved.isJsonPrimitive() && saved.getAsJsonPrimitive().isNumber()) {
            set(saved.getAsInt());
        }
    }
}
