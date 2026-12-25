// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The part of SVG's path language that VEYRA's icons use, turned into lines of points. */
final class Path {
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z]|-?(?:\\d+\\.?\\d*|\\.\\d+)");
    private static final int CURVE_PARTS = 16;

    private final List<List<float[]>> lines = new ArrayList<>();
    private final Matcher tokens;
    private float x;
    private float y;

    private Path(String text) {
        tokens = TOKEN.matcher(text);
    }

    static List<List<float[]>> parse(String text) {
        Path path = new Path(text);
        path.read();
        return path.lines;
    }

    private void read() {
        char command = ' ';
        boolean more = tokens.find();
        while (more) {
            if (Character.isLetter(tokens.group().charAt(0))) {
                command = tokens.group().charAt(0);
                if (command == 'z') {
                    float[] first = lines.getLast().getFirst();
                    to(first[0], first[1]);
                    more = tokens.find();
                    continue;
                }
                tokens.find();
            }
            step(command);
            command = command == 'M' ? 'L' : command;
            more = tokens.find();
        }
    }

    /** Reads one step. The first number has been found already. */
    private void step(char command) {
        boolean relative = Character.isLowerCase(command);
        float fromX = relative ? x : 0;
        float fromY = relative ? y : 0;
        float first = Float.parseFloat(tokens.group());
        switch (Character.toUpperCase(command)) {
            case 'M' -> {
                lines.add(new ArrayList<>());
                to(first + fromX, next() + fromY);
            }
            case 'L' -> to(first + fromX, next() + fromY);
            case 'H' -> to(first + fromX, y);
            case 'V' -> to(x, first + fromY);
            case 'C' ->
                curve(first + fromX, next() + fromY, next() + fromX, next() + fromY, next() + fromX, next() + fromY);
            case 'Q' -> {
                float bendX = first + fromX;
                float bendY = next() + fromY;
                float toX = next() + fromX;
                float toY = next() + fromY;
                curve(
                        x + (bendX - x) * 2 / 3,
                        y + (bendY - y) * 2 / 3,
                        toX + (bendX - toX) * 2 / 3,
                        toY + (bendY - toY) * 2 / 3,
                        toX,
                        toY);
            }
            case 'A' -> {
                next();
                next();
                boolean large = next() != 0;
                boolean clockwise = next() != 0;
                arc(first, large, clockwise, next() + fromX, next() + fromY);
            }
            default -> throw new IllegalArgumentException("Unknown step in a path: " + command);
        }
    }

    private float next() {
        if (!tokens.find()) {
            throw new IllegalArgumentException("A path ends too soon");
        }
        return Float.parseFloat(tokens.group());
    }

    private void to(float toX, float toY) {
        x = toX;
        y = toY;
        lines.getLast().add(new float[] {x, y});
    }

    private void curve(float ax, float ay, float bx, float by, float toX, float toY) {
        float fromX = x;
        float fromY = y;
        for (int i = 1; i <= CURVE_PARTS; i++) {
            float t = (float) i / CURVE_PARTS;
            float u = 1 - t;
            to(
                    u * u * u * fromX + 3 * u * u * t * ax + 3 * u * t * t * bx + t * t * t * toX,
                    u * u * u * fromY + 3 * u * u * t * ay + 3 * u * t * t * by + t * t * t * toY);
        }
    }

    /** Part of a circle: the icons have no other ellipses. */
    private void arc(float wanted, boolean large, boolean clockwise, float toX, float toY) {
        double halfX = (toX - x) / 2;
        double halfY = (toY - y) / 2;
        double half = Math.hypot(halfX, halfY);
        double radius = Math.max(wanted, half);
        double away = Math.sqrt(radius * radius - half * half) / half * (large == clockwise ? -1 : 1);
        double centreX = x + halfX - halfY * away;
        double centreY = y + halfY + halfX * away;
        double from = Math.atan2(y - centreY, x - centreX);
        double turn = Math.atan2(toY - centreY, toX - centreX) - from;
        if (clockwise && turn < 0) {
            turn += 2 * Math.PI;
        } else if (!clockwise && turn > 0) {
            turn -= 2 * Math.PI;
        }
        for (int i = 1; i < CURVE_PARTS; i++) {
            double angle = from + turn * i / CURVE_PARTS;
            to((float) (centreX + radius * Math.cos(angle)), (float) (centreY + radius * Math.sin(angle)));
        }
        to(toX, toY);
    }
}
