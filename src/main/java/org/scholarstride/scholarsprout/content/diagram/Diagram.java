package org.scholarstride.scholarsprout.content.diagram;

import java.util.List;

/**
 * A picture drawn by code for a generated item (docs#61). Contract: Diagram. Served inline with the item; clients
 * show it as an image, never as markup. A diagram that breaks the safe-SVG rules or has no alt text cannot be made.
 *
 * @param svg a complete SVG document with a viewBox
 * @param alt what the picture shows, for children who cannot see it
 */
public record Diagram(String svg, String alt) {

    public Diagram {
        if (alt == null || alt.isBlank()) {
            throw new IllegalArgumentException("a diagram needs alt text");
        }
        List<String> problems = SafeSvg.problems(svg == null ? "" : svg);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("unsafe diagram SVG: " + String.join("; ", problems));
        }
    }
}
