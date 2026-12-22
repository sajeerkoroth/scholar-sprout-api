package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.MapDiagrams;
import org.scholarstride.scholarsprout.content.diagram.MapDiagrams.Mark;
import org.scholarstride.scholarsprout.content.diagram.MapDiagrams.Place;

/**
 * Maps and positions for Grade 5 (chapter NCERT.MM5.C14, docs#60). Scope from the card: the four main directions only;
 * grids from 0 to 12, positions as (column, row); a grid square is 1 cm, no other scale. Atoms:
 * <ul>
 *   <li>{@code M.GEO.MAPS}: {@code direction-from-object} (with the direction arrow or the rising sun),
 *       {@code route-turns}, {@code nearest-stop}, {@code read-key} and {@code fewest-stops} (a metro map).</li>
 *   <li>{@code M.GEO.GRIDPOS}: {@code read-position}, {@code write-position}, {@code across-then-up} and
 *       {@code grid-route}.</li>
 * </ul>
 */
final class MapsGenerator extends ChapterGenerator {

    static final String MAPS = "M.GEO.MAPS";
    static final String GRID = "M.GEO.GRIDPOS";

    private static final List<String> COMPASS = DirectionsGenerator.COMPASS;
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<String> TOWN = List.of("school", "bank", "park", "lake", "temple", "clinic", "bakery",
        "library", "market", "garden");
    private static final List<String> CAMP = List.of("tent", "well", "tree", "hut", "gate", "pond", "bench", "bridge");
    private static final List<String> STATIONS = List.of("Park", "Fort", "Zoo", "Lake", "Museum", "Market", "Palace",
        "Temple");
    private static final List<String> ANIMALS = List.of("lion", "tiger", "zebra", "bear", "deer", "monkey", "peacock",
        "camel", "rhino", "hippo");

    /** One step right, up… on the page, by side: 0 top, 1 right, 2 bottom, 3 left. */
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {1, 0, -1, 0};

    MapsGenerator() {
        super("maps-grade5", Map.of(
            MAPS, List.of("direction-from-object", "route-turns", "nearest-stop", "read-key", "fewest-stops"),
            GRID, List.of("read-position", "write-position", "across-then-up", "grid-route")), Map.of(
            "direction-from-object", "directions on a map", "route-turns", "following a route",
            "nearest-stop", "finding the nearest stop", "read-key", "reading a map key",
            "fewest-stops", "planning a metro trip", "read-position", "finding a position on a grid",
            "write-position", "writing a position on a grid", "across-then-up", "going across first and then up",
            "grid-route", "moving along a grid"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(MAPS)) {
            return pick(rng, d == 1 ? List.of("direction-from-object", "nearest-stop", "read-key") : atoms(MAPS));
        }
        return pick(rng, d == 1 ? List.of("read-position", "across-then-up", "write-position") : atoms(GRID));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "direction-from-object" -> switch (rng.nextInt(5)) {
                case 0 -> risingSun(rng);
                case 1, 2 -> firstPlace(d, rng);
                default -> whichDirection(d, rng);
            };
            case "route-turns" -> rng.nextBoolean() ? followRoute(d, rng) : describeRoute(d, rng);
            case "nearest-stop" -> nearestStop(d, rng);
            case "read-key" -> rng.nextBoolean() ? countMarks(rng) : nextTo(rng);
            case "fewest-stops" -> metro(d, rng);
            case "read-position" -> readPosition(d, rng);
            case "write-position" -> writePosition(d, rng);
            case "across-then-up" -> acrossThenUp(d, rng);
            default -> d <= 2 || rng.nextBoolean() ? moveOnGrid(d, rng) : describeMove(d, rng);
        };
    }

    // Street maps

    /** The side of the page a direction is on, when north is on side {@code north}. */
    private static int side(int dir, int north) {
        return (dir + north) % 4;
    }

    /** Up to difficulty 3 north is at the top; then the direction arrow often points another way. */
    private static int north(int d, SplittableRandom rng) {
        return d <= 3 ? 0 : rng.nextInt(4);
    }

    private static List<String> shuffled(List<String> list, SplittableRandom rng) {
        List<String> out = new ArrayList<>(list);
        MulFacts69Generator.shuffle(out, rng);
        return out;
    }

    /** Adds places on free crossings, taking names from the end of {@code names}, until there are {@code total}. */
    private static void fill(List<Place> places, List<String> names, int total, SplittableRandom rng) {
        while (places.size() < total) {
            int x = rng.nextInt(MapDiagrams.STREETS_ACROSS);
            int y = rng.nextInt(MapDiagrams.STREETS_UP);
            if (at(places, x, y) == null) {
                places.add(new Place(names.remove(names.size() - 1), x, y));
            }
        }
    }

    private static Place at(List<Place> places, int x, int y) {
        return places.stream().filter(p -> p.x() == x && p.y() == y).findFirst().orElse(null);
    }

    private static boolean onMap(int x, int y) {
        return x >= 0 && x < MapDiagrams.STREETS_ACROSS && y >= 0 && y < MapDiagrams.STREETS_UP;
    }

    private static String arrowNote(int north) {
        return north == 0 ? "" : " Look at the direction arrow: N is not at the top of this map.";
    }

    private static Question risingSun(SplittableRandom rng) {
        String name = pick(rng, NAMES);
        int k = between(rng, 1, 3);
        String where = List.of("", "on " + name + "'s right", "behind " + name, "on " + name + "'s left").get(k);
        int answer = (1 + k) % 4;
        Map<String, String> wrong = new LinkedHashMap<>();
        if (k != 2) {
            wrong.put(COMPASS.get((answer + 2) % 4), ErrorTags.LEFT_RIGHT_MIXED);
        }
        for (int i = 0; i < 4; i++) {
            if (i != answer) {
                wrong.putIfAbsent(COMPASS.get(i), ErrorTags.DIRECTION_MIXED);
            }
        }
        return Question.choice("direction-from-object", "Early in the morning " + name + " stands facing the rising sun. "
                + "Which direction is " + where + "?", COMPASS.get(answer), wrong,
            "The sun rises in the east. Stand up, pretend to face it, and point.",
            "Facing east, " + COMPASS.get(answer) + " is " + where + ".");
    }

    /** Two places on the same street, and three more. */
    private static Question whichDirection(int d, SplittableRandom rng) {
        List<String> names = shuffled(TOWN, rng);
        int north = north(d, rng);
        List<Place> places = new ArrayList<>();
        fill(places, names, 1, rng);
        Place a = places.get(0);
        int dir;
        int far;
        do {
            dir = rng.nextInt(4);
            far = between(rng, 1, 3);
        } while (!onMap(a.x() + far * DX[side(dir, north)], a.y() + far * DY[side(dir, north)]));
        Place b = new Place(names.remove(names.size() - 1), a.x() + far * DX[side(dir, north)],
            a.y() + far * DY[side(dir, north)]);
        places.add(b);
        fill(places, names, 5, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (north != 0) {
            wrong.put(COMPASS.get(side(dir, north)), ErrorTags.MAP_NORTH_IGNORED);
        }
        for (int i = 0; i < 4; i++) {
            if (i != dir) {
                wrong.putIfAbsent(COMPASS.get(i), ErrorTags.DIRECTION_MIXED);
            }
        }
        return Question.choice("direction-from-object", "Look at the map. In which direction is the " + b.name()
                + " from the " + a.name() + "?", COMPASS.get(dir), wrong,
            "Put your finger on the " + a.name() + " and move it to the " + b.name() + "." + (north == 0
                ? " The direction arrow points to N." : arrowNote(north)),
            "From the " + a.name() + " you go " + COMPASS.get(dir) + " to get to the " + b.name() + ".")
            .withDiagram(MapDiagrams.streetMap(shuffledPlaces(places, rng), List.of(), north));
    }

    private static List<Place> shuffledPlaces(List<Place> places, SplittableRandom rng) {
        List<Place> out = new ArrayList<>(places);
        MulFacts69Generator.shuffle(out, rng);
        return out;
    }

    private static Place firstOn(List<Place> places, Place from, int side) {
        for (int i = 1; i < 5; i++) {
            Place p = at(places, from.x() + i * DX[side], from.y() + i * DY[side]);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    private static Question firstPlace(int d, SplittableRandom rng) {
        while (true) {
            List<Place> places = new ArrayList<>();
            fill(places, shuffled(TOWN, rng), 7, rng);
            int north = north(d, rng);
            int dir = rng.nextInt(4);
            Place a = places.get(0);
            Place b = firstOn(places, a, side(dir, north));
            if (b == null) {
                continue;
            }
            Map<String, String> wrong = new LinkedHashMap<>();
            if (north != 0) {
                Place p = firstOn(places, a, dir);
                if (p != null) {
                    wrong.put("the " + p.name(), ErrorTags.MAP_NORTH_IGNORED);
                }
            }
            for (Place p : places) {
                if (p != a && p != b) {
                    wrong.putIfAbsent("the " + p.name(), ErrorTags.DIRECTION_MIXED);
                }
            }
            return Question.choice("direction-from-object", "Look at the map. You walk " + COMPASS.get(dir)
                    + " along the street from the " + a.name() + ". Which place do you get to first?", "the " + b.name(), wrong,
                "Find the direction arrow first, then the " + a.name() + "." + arrowNote(north),
                "Going " + COMPASS.get(dir) + " from the " + a.name() + ", you get to the " + b.name() + " first.")
                .withDiagram(MapDiagrams.streetMap(places, List.of(), north));
        }
    }

    /** A walk along the streets: a start, a first side of the page, then left (−1) or right (+1) turns. */
    private record Walk(List<Place> corners, int side, List<Integer> turns, List<Integer> blocks) {

        Place end() {
            return corners.get(corners.size() - 1);
        }
    }

    /** The walk, or null when it leaves the map. */
    private static Walk walk(Place start, int side, List<Integer> turns, List<Integer> blocks) {
        List<Place> corners = new ArrayList<>(List.of(start));
        int s = side;
        for (int i = 0; i < blocks.size(); i++) {
            if (i > 0) {
                s = Math.floorMod(s + turns.get(i - 1), 4);
            }
            Place p = corners.get(i);
            int x = p.x() + blocks.get(i) * DX[s];
            int y = p.y() + blocks.get(i) * DY[s];
            if (!onMap(x, y)) {
                return null;
            }
            corners.add(new Place("", x, y));
        }
        return new Walk(corners, side, turns, blocks);
    }

    private static Walk randomWalk(int turnCount, SplittableRandom rng) {
        while (true) {
            Place start = new Place("", rng.nextInt(MapDiagrams.STREETS_ACROSS), rng.nextInt(MapDiagrams.STREETS_UP));
            List<Integer> turns = new ArrayList<>();
            List<Integer> blocks = new ArrayList<>(List.of(between(rng, 1, 3)));
            for (int i = 0; i < turnCount; i++) {
                turns.add(rng.nextBoolean() ? 1 : -1);
                blocks.add(between(rng, 1, 3));
            }
            Walk w = walk(start, rng.nextInt(4), turns, blocks);
            if (w != null) {
                return w;
            }
        }
    }

    private static String turnWord(int turn) {
        return turn == 1 ? "right" : "left";
    }

    private static int directionOf(int side, int north) {
        return Math.floorMod(side - north, 4);
    }

    private static Question followRoute(int d, SplittableRandom rng) {
        Walk w = randomWalk(d <= 3 ? 1 : 2, rng);
        int north = north(d, rng);
        List<String> names = shuffled(TOWN, rng);
        List<Place> places = new ArrayList<>();
        Place start = new Place(names.remove(names.size() - 1), w.corners().get(0).x(), w.corners().get(0).y());
        Place end = new Place(names.remove(names.size() - 1), w.end().x(), w.end().y());
        places.add(start);
        places.add(end);
        // A place where the walk ends when left and right are swapped.
        Walk swapped = walk(start, w.side(), w.turns().stream().map(t -> -t).toList(), w.blocks());
        String trap = null;
        if (swapped != null && at(places, swapped.end().x(), swapped.end().y()) == null) {
            trap = names.remove(names.size() - 1);
            places.add(new Place(trap, swapped.end().x(), swapped.end().y()));
        }
        fill(places, names, 6, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (Place p : places) {
            if (p != start && p != end) {
                wrong.put("the " + p.name(), p.name().equals(trap) ? ErrorTags.LEFT_RIGHT_MIXED : ErrorTags.DIRECTION_MIXED);
            }
        }
        StringBuilder said = new StringBuilder("Walk " + count(w.blocks().get(0), "block", "blocks") + " "
            + COMPASS.get(directionOf(w.side(), north)));
        for (int i = 0; i < w.turns().size(); i++) {
            said.append(", turn ").append(turnWord(w.turns().get(i))).append(" and walk ")
                .append(count(w.blocks().get(i + 1), "block", "blocks"));
        }
        return Question.choice("route-turns", "Start at the " + start.name() + ". " + said
                + ". Which place do you get to? One block is from one crossing to the next.", "the " + end.name(), wrong,
            "Follow the route with your finger, and turn the map so that you always face the way you walk." + arrowNote(north),
            "The route ends at the " + end.name() + ".")
            .withDiagram(MapDiagrams.streetMap(shuffledPlaces(places, rng), List.of(), north));
    }

    private static Question describeRoute(int d, SplittableRandom rng) {
        int turnCount = d <= 2 ? 1 : 2;
        Walk w = randomWalk(turnCount, rng);
        int north = north(d, rng);
        int dir = directionOf(w.side(), north);
        List<String> names = shuffled(TOWN, rng);
        Place start = new Place(names.get(0), w.corners().get(0).x(), w.corners().get(0).y());
        Place end = new Place(names.get(1), w.end().x(), w.end().y());
        String answer = said(dir, w.turns());
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int other : List.of(dir, (dir + 2) % 4)) {
            for (int code = 0; code < 1 << turnCount; code++) {
                List<Integer> turns = new ArrayList<>();
                for (int i = 0; i < turnCount; i++) {
                    turns.add((code >> i & 1) == 0 ? 1 : -1);
                }
                String text = said(other, turns);
                if (!text.equals(answer) && (turnCount == 1 || other == dir)) {
                    wrong.put(text, other == dir ? ErrorTags.LEFT_RIGHT_MIXED : ErrorTags.DIRECTION_MIXED);
                }
            }
        }
        return Question.choice("route-turns", "The thick line is a route from the " + start.name() + " to the " + end.name()
                + ". Which words describe it?", answer, wrong,
            "Start at the " + start.name() + ". Turn the map so that you always face the way you walk." + arrowNote(north),
            "From the " + start.name() + ": " + answer + ".")
            .withDiagram(MapDiagrams.streetMap(List.of(start, end), w.corners(), north));
    }

    private static String said(int dir, List<Integer> turns) {
        StringBuilder b = new StringBuilder("go " + COMPASS.get(dir));
        turns.forEach(t -> b.append(", then turn ").append(turnWord(t)));
        return b.toString();
    }

    private static int blocks(Place a, Place b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }

    private static Question nearestStop(int d, SplittableRandom rng) {
        int stops = d == 1 ? 3 : 4;
        while (true) {
            List<Place> places = new ArrayList<>();
            List<String> names = new ArrayList<>(List.of("stop D", "stop C", "stop B", "stop A").subList(4 - stops, 4));
            names.add(pick(rng, TOWN));
            fill(places, names, stops + 1, rng);
            Place from = places.get(0);
            Set<Integer> far = new HashSet<>();
            places.subList(1, places.size()).forEach(p -> far.add(blocks(from, p)));
            if (far.size() < stops) {
                continue;
            }
            int least = Collections.min(far);
            Map<String, String> wrong = new LinkedHashMap<>();
            String answer = null;
            for (Place p : places.subList(1, places.size())) {
                if (blocks(from, p) == least) {
                    answer = p.name();
                } else {
                    wrong.put(p.name(), ErrorTags.NOT_COMPARED_ALL);
                }
            }
            return Question.choice("nearest-stop", "You are at the " + from.name() + ". Which bus stop is the shortest walk "
                    + "along the streets?", answer, wrong,
                "Count the blocks along the streets to every bus stop. You cannot cut across.",
                "The walk to " + answer + " is only " + count(least, "block", "blocks") + ".")
                .withDiagram(MapDiagrams.streetMap(places, List.of(), 0));
        }
    }

    // A map with a key

    private static Question countMarks(SplittableRandom rng) {
        List<String> key = shuffled(CAMP, rng).subList(0, 4);
        List<Integer> counts = new ArrayList<>(List.of(1, 2, 3, 4));
        MulFacts69Generator.shuffle(counts, rng);
        List<Mark> squares = new ArrayList<>();
        for (Mark m : Mark.values()) {
            squares.addAll(Collections.nCopies(counts.get(m.ordinal()), m));
        }
        squares.addAll(Collections.nCopies(6, null));
        MulFacts69Generator.shuffle(squares, rng);
        int asked = rng.nextInt(4);
        int answer = counts.get(asked);
        Mistakes wrong = new Mistakes(answer, 1, 16);
        counts.forEach(c -> wrong.add(c, ErrorTags.KEY_MISREAD));
        wrong.add(10, ErrorTags.COUNTED_ALL);
        String name = key.get(asked);
        String many = name.equals("bench") ? "benches" : name + "s";
        return Question.number("read-key", "This is a map of a bird-watching camp. How many " + many + " are there?",
            answer, wrong, "Find the mark for this in the key first. Do not count the one in the key.",
            "The key shows that a " + Mark.values()[asked].word() + " stands for a " + name + ". There "
                + (answer == 1 ? "is " : "are ") + count(answer, name, many) + " on the map.")
            .withDiagram(MapDiagrams.keyMap(squares, key));
    }

    /** What is just north, south, east or west of the only gate (say) on the map. */
    private static Question nextTo(SplittableRandom rng) {
        List<String> key = shuffled(CAMP, rng).subList(0, 4);
        int only = rng.nextInt(4);
        int size = MapDiagrams.KEY_MAP_SIZE;
        while (true) {
            List<Mark> squares = new ArrayList<>();
            for (int i = 0; i < size * size; i++) {
                int k = rng.nextInt(5);
                squares.add(k == 4 || k == only ? null : Mark.values()[k]);
            }
            int x = rng.nextInt(size);
            int y = rng.nextInt(size);
            squares.set((size - 1 - y) * size + x, Mark.values()[only]);
            int dir = rng.nextInt(4);
            Mark found = markAt(squares, x + DX[dir], y + DY[dir]);
            if (found == null) {
                continue;
            }
            Mark behind = markAt(squares, x - DX[dir], y - DY[dir]);
            Map<String, String> wrong = new LinkedHashMap<>();
            for (Mark m : Mark.values()) {
                if (m != found) {
                    wrong.put("a " + key.get(m.ordinal()), m == behind ? ErrorTags.DIRECTION_MIXED : ErrorTags.KEY_MISREAD);
                }
            }
            String ref = key.get(only);
            wrong.remove("a " + ref);
            if (behind != null && behind != found && dir % 2 == 1) {
                wrong.put("a " + key.get(behind.ordinal()), ErrorTags.LEFT_RIGHT_MIXED);
            }
            String answer = "a " + key.get(found.ordinal());
            return Question.choice("read-key", "This is a map of a camp, with north at the top. What is in the square just "
                    + COMPASS.get(dir) + " of the " + ref + "?", answer, wrong,
                "Use the key to find the " + ref + " on the map. Then move one square and use the key again.",
                "The mark just " + COMPASS.get(dir) + " of the " + ref + " is a " + found.word() + ". It stands for " + answer
                    + ".")
                .withDiagram(MapDiagrams.keyMap(squares, key));
        }
    }

    private static Mark markAt(List<Mark> squares, int x, int y) {
        int size = MapDiagrams.KEY_MAP_SIZE;
        return x < 0 || y < 0 || x >= size || y >= size ? null : squares.get((size - 1 - y) * size + x);
    }

    // A metro map

    private static Question metro(int d, SplittableRandom rng) {
        List<String> names = shuffled(STATIONS, rng);
        String from = names.get(0);
        String change = names.get(1);
        String end = names.get(2);
        List<Integer> between = new ArrayList<>(List.of(1, 2, 3, 4, 5));
        MulFacts69Generator.shuffle(between, rng);
        between = List.copyOf(between.subList(0, 3));
        int tail = rng.nextInt(3);
        int more = between(rng, 1, 3);
        int best = between.indexOf(Collections.min(between));
        int form = d <= 2 ? rng.nextInt(2) : rng.nextInt(4);
        var picture = MapDiagrams.metroMap(from, change, end, between, tail, more);
        String stops = " Count every station where the train stops after " + from + ", and the last one too.";
        if (form == 0) {
            Map<String, String> wrong = new LinkedHashMap<>();
            for (int i = 0; i < 3; i++) {
                if (i != best) {
                    wrong.put("the " + MapDiagrams.LINE_COLOURS.get(i) + " line", ErrorTags.MORE_STOPS_CHOSEN);
                }
            }
            wrong.put("all three are the same", ErrorTags.NOT_COMPARED_ALL);
            String answer = "the " + MapDiagrams.LINE_COLOURS.get(best) + " line";
            return Question.choice("fewest-stops", "You go by metro from " + from + " to " + change
                    + ". Which line has the fewest stops?", answer, wrong,
                "Count the small stations between " + from + " and " + change + " on each line.",
                "On " + answer + " there " + (between.get(best) == 1 ? "is only 1 station" : "are only " + between.get(best)
                    + " stations") + " in between, fewer than on the others.").offeringAll().withDiagram(picture);
        }
        if (form == 1) {
            int line = rng.nextInt(3);
            int answer = between.get(line) + 1;
            Mistakes wrong = new Mistakes(answer, 1, 20).add(answer - 1, ErrorTags.ROUTE_PART_LEFT_OUT)
                .add(answer + 1, ErrorTags.COUNTED_BOTH_ENDS);
            between.forEach(b -> wrong.add(b + 1, ErrorTags.KEY_MISREAD));
            String colour = MapDiagrams.LINE_COLOURS.get(line);
            return Question.number("fewest-stops", "You take the " + colour + " line from " + from + " to " + change + "."
                    + stops + " How many stops is that?", answer, wrong,
                "Use the key to find your line, then move your finger from station to station.",
                "There " + (answer == 2 ? "is 1 station" : "are " + (answer - 1) + " stations") + " in between, and then "
                    + change + ": " + (answer - 1) + " + 1 = " + answer + " stops.").withDiagram(picture);
        }
        // To the end of the line that goes on: staying on it, or changing to save stops.
        boolean stay = form == 2;
        String colour = MapDiagrams.LINE_COLOURS.get(tail);
        int first = between.get(stay ? tail : best) + 1;
        int answer = first + more;
        Mistakes wrong = new Mistakes(answer, 1, 20).add(first, ErrorTags.ROUTE_PART_LEFT_OUT)
            .add(answer + 1, ErrorTags.COUNTED_BOTH_ENDS);
        between.forEach(b -> wrong.add(b + 1 + more, stay ? ErrorTags.KEY_MISREAD : ErrorTags.MORE_STOPS_CHOSEN));
        wrong.add(answer - 1, ErrorTags.ROUTE_PART_LEFT_OUT);
        return Question.number("fewest-stops", "You go by metro from " + from + " to " + end + (stay
                ? " and stay on the " + colour + " line all the way."
                : ". You may change lines at " + change + ", and you want the fewest stops.") + stops
                + " How many stops is that?", answer, wrong,
            stay ? "Use the key to find your line, then move your finger from station to station."
                : "First find the line with the fewest stations to " + change + ". Then count on to " + end + ".",
            "It is " + count(first, "stop", "stops") + " to " + change + (stay ? "" : " on the "
                + MapDiagrams.LINE_COLOURS.get(best) + " line") + " and " + more + " more to " + end + ": " + first + " + "
                + more + " = " + answer + " stops.").withDiagram(picture);
    }

    // Numbered grids

    private static int gridSize(int d) {
        return d == 1 ? 6 : d == 2 ? 8 : d == 3 ? 10 : 12;
    }

    static String position(int x, int y) {
        return "(" + x + ", " + y + ")";
    }

    /** Animals in different rows; the first is at a position whose column and row differ. */
    private static List<Place> zoo(int size, int animals, SplittableRandom rng) {
        List<String> names = shuffled(ANIMALS, rng);
        int x;
        int y;
        do {
            x = between(rng, 1, size);
            y = between(rng, 1, size);
        } while (x == y);
        List<Place> places = new ArrayList<>(List.of(new Place(names.get(0), x, y)));
        // Another animal where a child who mixes up column and row would look.
        places.add(new Place(names.get(1), y, x));
        Set<Integer> rows = new HashSet<>(Set.of(x, y));
        while (places.size() < animals) {
            int row = between(rng, 1, size);
            if (rows.add(row)) {
                places.add(new Place(names.get(places.size()), between(rng, 1, size), row));
            }
        }
        return places;
    }

    private static Question readPosition(int d, SplittableRandom rng) {
        int size = gridSize(d);
        List<Place> places = zoo(size, d == 1 ? 4 : 5, rng);
        Place a = places.get(0);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (Place p : places.subList(1, places.size())) {
            wrong.put("the " + p.name(), p == places.get(1) ? ErrorTags.COLUMN_ROW_SWAPPED
                : ErrorTags.GRID_LINE_MISREAD);
        }
        return Question.choice("read-position", "This is a zoo map. Positions are written (column, row). Which animal is at "
                + position(a.x(), a.y()) + "?", "the " + a.name(), wrong,
            "Go across to the column first, and then up to the row.",
            "Go " + a.x() + " across and " + a.y() + " up. You get to the " + a.name() + ".")
            .withDiagram(MapDiagrams.numberedGrid(size, shuffledPlaces(places, rng)));
    }

    /** Wrong positions near (x, y), all on the grid. */
    private static Map<String, String> wrongPositions(int x, int y, int size) {
        Map<String, String> wrong = new LinkedHashMap<>();
        addPosition(wrong, y, x, x, y, size, ErrorTags.COLUMN_ROW_SWAPPED);
        addPosition(wrong, x + 1, y, x, y, size, ErrorTags.OFF_BY_ONE);
        addPosition(wrong, x, y - 1, x, y, size, ErrorTags.OFF_BY_ONE);
        addPosition(wrong, x - 1, y, x, y, size, ErrorTags.OFF_BY_ONE);
        return wrong;
    }

    private static void addPosition(Map<String, String> wrong, int x, int y, int rightX, int rightY, int size,
                                    String tag) {
        if (x >= 0 && y >= 0 && x <= size && y <= size && (x != rightX || y != rightY)) {
            wrong.putIfAbsent(position(x, y), tag);
        }
    }

    private static Question writePosition(int d, SplittableRandom rng) {
        int size = gridSize(d);
        List<Place> places = zoo(size, d == 1 ? 3 : 4, rng);
        Place a = places.get(0);
        return Question.choice("write-position", "This is a zoo map. Positions are written (column, row). What is the "
                + "position of the " + a.name() + "?", position(a.x(), a.y()), wrongPositions(a.x(), a.y(), size),
            "Read the number along the bottom first, and then the number up the side.",
            "The " + a.name() + " is in column " + a.x() + " and row " + a.y() + ", so its position is "
                + position(a.x(), a.y()) + ".")
            .withDiagram(MapDiagrams.numberedGrid(size, shuffledPlaces(places, rng)));
    }

    private static Question acrossThenUp(int d, SplittableRandom rng) {
        int size = gridSize(d);
        List<Place> places = zoo(size, d == 1 ? 3 : 4, rng);
        Place a = places.get(0);
        boolean across = rng.nextBoolean();
        int answer = across ? a.x() : a.y();
        int other = across ? a.y() : a.x();
        Mistakes wrong = new Mistakes(answer, 0, 24).add(other, ErrorTags.COLUMN_ROW_SWAPPED)
            .add(answer + other, ErrorTags.ACROSS_UP_ADDED);
        return Question.number("across-then-up", "You start at (0, 0) on this zoo map and walk to the " + a.name()
                + ", first across and then up. How many squares do you go " + (across ? "across" : "up") + "?", answer, wrong,
            across ? "Going across is along the bottom. Look straight down from the animal."
                : "Going up is along the side. Look straight to the left from the animal.",
            "The " + a.name() + " is at " + position(a.x(), a.y()) + ": " + a.x() + " across and " + a.y() + " up.")
            .withDiagram(MapDiagrams.numberedGrid(size, shuffledPlaces(places, rng)));
    }

    private static String cm(int n, int dir) {
        return n + " cm " + COMPASS.get(dir);
    }

    private static Question moveOnGrid(int d, SplittableRandom rng) {
        int size = gridSize(d);
        int x;
        int y;
        int h;
        int v;
        do {
            x = between(rng, 0, size);
            y = between(rng, 0, size);
            h = between(rng, 1, Math.min(6, size - 1)) * (rng.nextBoolean() ? 1 : -1);
            v = between(rng, 1, Math.min(6, size - 1)) * (rng.nextBoolean() ? 1 : -1);
        } while (x + h < 0 || x + h > size || y + v < 0 || y + v > size);
        int endX = x + h;
        int endY = y + v;
        Map<String, String> wrong = new LinkedHashMap<>();
        addPosition(wrong, x - h, endY, endX, endY, size, ErrorTags.DIRECTION_MIXED);
        addPosition(wrong, endX, y - v, endX, endY, size, ErrorTags.DIRECTION_MIXED);
        addPosition(wrong, endX, y, endX, endY, size, ErrorTags.ROUTE_PART_LEFT_OUT);
        addPosition(wrong, x, endY, endX, endY, size, ErrorTags.ROUTE_PART_LEFT_OUT);
        addPosition(wrong, endY, endX, endX, endY, size, ErrorTags.COLUMN_ROW_SWAPPED);
        String sideways = cm(Math.abs(h), h > 0 ? 1 : 3);
        String upDown = cm(Math.abs(v), v > 0 ? 0 : 2);
        boolean sidewaysFirst = rng.nextBoolean();
        return Question.choice("grid-route", "An ant is at " + position(x, y) + " on this grid. North is up, and each square is "
                + "1 cm wide. The ant walks " + (sidewaysFirst ? sideways : upDown) + " and then "
                + (sidewaysFirst ? upDown : sideways) + ". Where is it now? Positions are written (column, row).",
            position(endX, endY), wrong,
            "Going east or west changes the column. Going north or south changes the row.",
            "The column goes from " + x + " to " + endX + " and the row from " + y + " to " + endY + ", so the ant is at "
                + position(endX, endY) + ".")
            .withDiagram(MapDiagrams.numberedGrid(size, List.of(new Place("ant", x, y))));
    }

    private static Question describeMove(int d, SplittableRandom rng) {
        int size = gridSize(d);
        List<Place> places;
        int h;
        int v;
        do {
            places = List.of(new Place("ant", between(rng, 0, size), between(rng, 0, size)),
                new Place("sugar", between(rng, 0, size), between(rng, 0, size)));
            h = places.get(1).x() - places.get(0).x();
            v = places.get(1).y() - places.get(0).y();
        } while (h == 0 || v == 0 || Math.abs(h) == Math.abs(v));
        int hDir = h > 0 ? 1 : 3;
        int vDir = v > 0 ? 0 : 2;
        int across = Math.abs(h);
        int up = Math.abs(v);
        String answer = cm(across, hDir) + ", then " + cm(up, vDir);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(cm(across, (hDir + 2) % 4) + ", then " + cm(up, vDir), ErrorTags.DIRECTION_MIXED);
        wrong.put(cm(across, hDir) + ", then " + cm(up, (vDir + 2) % 4), ErrorTags.DIRECTION_MIXED);
        wrong.put(cm(up, hDir) + ", then " + cm(across, vDir), ErrorTags.COLUMN_ROW_SWAPPED);
        return Question.choice("grid-route", "North is up on this grid, and each square is 1 cm wide. How can the ant walk to "
                + "the sugar?", answer, wrong,
            "Count the squares sideways first, and then the squares up or down.",
            "The ant walks " + answer + ".").withDiagram(MapDiagrams.numberedGrid(size, places));
    }
}
