package org.scholarstride.scholarsprout.content.diagram;

import java.util.Locale;

/**
 * A small SVG writer for {@link Diagrams}. It writes only fixed shape elements with numeric attributes and colours
 * from {@link Fill}; the only free text is escaped. Nothing that could run code or load a file can be written.
 */
final class Svg {

    /** The only colours a diagram uses (high contrast on white). */
    enum Fill {
        NONE("none"), PAPER("#ffffff"), SHADE("#2a9d8f"), ACCENT("#f4a261"), INK("#1f2937");

        final String css;

        Fill(String css) {
            this.css = css;
        }
    }

    enum Anchor {
        START("start"), MIDDLE("middle"), END("end");

        final String css;

        Anchor(String css) {
            this.css = css;
        }
    }

    private static final double STROKE = 2;

    private final double width;
    private final double height;
    private final StringBuilder body = new StringBuilder();

    Svg(double width, double height) {
        this.width = width;
        this.height = height;
    }

    Svg rect(double x, double y, double w, double h, Fill fill) {
        body.append("<rect x=\"").append(num(x)).append("\" y=\"").append(num(y)).append("\" width=\"")
            .append(num(w)).append("\" height=\"").append(num(h)).append('"');
        return shapeEnd(fill);
    }

    Svg circle(double cx, double cy, double r, Fill fill) {
        body.append("<circle cx=\"").append(num(cx)).append("\" cy=\"").append(num(cy)).append("\" r=\"")
            .append(num(r)).append('"');
        return shapeEnd(fill);
    }

    /** A pie slice from {@code fromTurn} to {@code toTurn} (0 = top, clockwise, 1 = a full turn). */
    Svg sector(double cx, double cy, double r, double fromTurn, double toTurn, Fill fill) {
        double a0 = fromTurn * 2 * Math.PI;
        double a1 = toTurn * 2 * Math.PI;
        int large = toTurn - fromTurn > 0.5 ? 1 : 0;
        body.append("<path d=\"M").append(num(cx)).append(' ').append(num(cy))
            .append(" L").append(num(cx + r * Math.sin(a0))).append(' ').append(num(cy - r * Math.cos(a0)))
            .append(" A").append(num(r)).append(' ').append(num(r)).append(" 0 ").append(large).append(" 1 ")
            .append(num(cx + r * Math.sin(a1))).append(' ').append(num(cy - r * Math.cos(a1))).append(" Z\"");
        return shapeEnd(fill);
    }

    /** A closed shape through the given x, y pairs. */
    Svg polygon(Fill fill, double... xy) {
        if (xy.length < 6 || xy.length % 2 != 0) {
            throw new IllegalArgumentException("a polygon needs at least 3 x, y pairs");
        }
        body.append("<polygon points=\"");
        for (int i = 0; i < xy.length; i += 2) {
            body.append(i == 0 ? "" : " ").append(num(xy[i])).append(',').append(num(xy[i + 1]));
        }
        body.append('"');
        return shapeEnd(fill);
    }

    Svg line(double x1, double y1, double x2, double y2, double strokeWidth) {
        return line(x1, y1, x2, y2, strokeWidth, Fill.INK);
    }

    Svg line(double x1, double y1, double x2, double y2, double strokeWidth, Fill colour) {
        body.append("<line x1=\"").append(num(x1)).append("\" y1=\"").append(num(y1)).append("\" x2=\"")
            .append(num(x2)).append("\" y2=\"").append(num(y2)).append("\" stroke=\"").append(colour.css)
            .append("\" stroke-width=\"").append(num(strokeWidth)).append("\" stroke-linecap=\"round\"/>");
        return this;
    }

    /** An open curve from (x1, y1) to (x2, y2), bent towards the control point (cx, cy); never filled. */
    Svg curve(double x1, double y1, double cx, double cy, double x2, double y2, double strokeWidth) {
        body.append("<path d=\"M").append(num(x1)).append(' ').append(num(y1)).append(" Q").append(num(cx))
            .append(' ').append(num(cy)).append(' ').append(num(x2)).append(' ').append(num(y2))
            .append("\" fill=\"").append(Fill.NONE.css).append("\" stroke=\"").append(Fill.INK.css)
            .append("\" stroke-width=\"").append(num(strokeWidth)).append("\" stroke-linecap=\"round\"/>");
        return this;
    }

    Svg text(double x, double y, String text, double size, Anchor anchor) {
        body.append("<text x=\"").append(num(x)).append("\" y=\"").append(num(y)).append("\" font-size=\"")
            .append(num(size)).append("\" text-anchor=\"").append(anchor.css).append("\" fill=\"")
            .append(Fill.INK.css).append("\" font-family=\"sans-serif\" font-weight=\"600\">")
            .append(escape(text)).append("</text>");
        return this;
    }

    /** The finished document; {@code title} is the alt text, so the file describes itself when opened alone. */
    String build(String title) {
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + num(width) + ' ' + num(height)
            + "\" role=\"img\"><title>" + escape(title) + "</title>" + body + "</svg>";
    }

    private Svg shapeEnd(Fill fill) {
        body.append(" fill=\"").append(fill.css).append("\" stroke=\"").append(Fill.INK.css)
            .append("\" stroke-width=\"").append(num(STROKE)).append("\" stroke-linejoin=\"round\"/>");
        return this;
    }

    /** Numbers with at most two decimals and no trailing zeros, the same on every machine. */
    static String num(double v) {
        if (!Double.isFinite(v)) {
            throw new IllegalArgumentException("not a finite number: " + v);
        }
        double rounded = Math.round(v * 100) / 100.0;
        if (rounded == Math.rint(rounded)) {
            return Long.toString((long) rounded);
        }
        String s = String.format(Locale.ROOT, "%.2f", rounded);
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }

    /** Escapes text for element content and attributes; control characters are dropped. */
    static String escape(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> {
                    if (c >= 0x20 || c == '\t') {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}
