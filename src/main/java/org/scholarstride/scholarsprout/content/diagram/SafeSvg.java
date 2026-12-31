package org.scholarstride.scholarsprout.content.diagram;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The safe-SVG rules of the media repo ({@code scholar-sprout-media/tools/checks.mjs}, {@code svgProblems} and the
 * SVG size limit), so drawn diagrams meet the same bar as hand-made media (docs#61). Keep the two in step.
 */
public final class SafeSvg {

    /** Same limit as an SVG in the media repo. */
    public static final int MAX_BYTES = 100 * 1024;

    private static final Pattern START = Pattern.compile("^\\s*(<\\?xml[^>]*>\\s*)?<svg[\\s>]");
    private static final Pattern VIEW_BOX = Pattern.compile("<svg[^>]*\\sviewBox=\"");
    private static final Pattern SCRIPT = Pattern.compile("<script", Pattern.CASE_INSENSITIVE);
    private static final Pattern FOREIGN = Pattern.compile("<foreignObject", Pattern.CASE_INSENSITIVE);
    private static final Pattern HANDLER = Pattern.compile("\\son[a-z]+\\s*=", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCTYPE = Pattern.compile("<!ENTITY|<!DOCTYPE", Pattern.CASE_INSENSITIVE);
    private static final Pattern HREF = Pattern.compile("(?:xlink:)?href\\s*=\\s*[\"']([^\"']*)[\"']",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern URL = Pattern.compile("url\\(\\s*['\"]?(?!#)", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMPORT = Pattern.compile("@import", Pattern.CASE_INSENSITIVE);

    private static final Pattern MOVES = Pattern.compile("<(animate|set[\\s>])|@keyframes|\\banimation(-[a-z]+)?\\s*:",
        Pattern.CASE_INSENSITIVE);

    private SafeSvg() {
    }

    /** Everything wrong with {@code svg}; empty when it is safe to serve. */
    public static List<String> problems(String svg) {
        List<String> problems = new ArrayList<>();
        if (!START.matcher(svg).find()) {
            problems.add("must start with <svg>");
        }
        if (!VIEW_BOX.matcher(svg).find()) {
            problems.add("needs a viewBox so it scales");
        }
        if (SCRIPT.matcher(svg).find()) {
            problems.add("contains <script>");
        }
        if (FOREIGN.matcher(svg).find()) {
            problems.add("contains <foreignObject>");
        }
        if (HANDLER.matcher(svg).find()) {
            problems.add("contains an event handler attribute (on...=)");
        }
        if (DOCTYPE.matcher(svg).find()) {
            problems.add("contains a DOCTYPE or ENTITY");
        }
        Matcher href = HREF.matcher(svg);
        while (href.find()) {
            if (!href.group(1).startsWith("#")) {
                problems.add("links outside the file (" + href.group(1) + ")");
            }
        }
        if (URL.matcher(svg).find()) {
            problems.add("uses url() to something outside the file");
        }
        if (IMPORT.matcher(svg).find()) {
            problems.add("uses @import");
        }
        if (MOVES.matcher(svg).find()) {
            problems.add("moves by itself; draw each stage as its own picture");
        }
        int bytes = svg.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > MAX_BYTES) {
            problems.add(bytes + " bytes, limit " + MAX_BYTES);
        }
        return problems;
    }
}
