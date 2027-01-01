package org.eu.autogex.export;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.eu.autogex.core.Automaton;
import org.eu.autogex.core.State;
import org.eu.autogex.models.DFA;
import org.eu.autogex.models.ENFA;
import org.eu.autogex.models.NFA;

/**
 * Exports automata as LaTeX diagrams. Load <code>&#92;usepackage{tikz}</code> and <code>
 * &#92;usetikzlibrary{automata,positioning}</code> in the preamble and put the returned picture in
 * the document body.
 *
 * <pre>{@code
 * DFA dfa = new Regex("a*").getAutomaton();
 * String picture = TikzExporter.toTikz(dfa);
 * }</pre>
 */
public final class TikzExporter extends AbstractExporter {

    private TikzExporter() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Exports a deterministic finite automaton.
     *
     * @param dfa the automaton to draw
     * @return a TikZ picture with one edge per ordered pair of connected states
     */
    public static String toTikz(DFA dfa) {
        return render(dfa, consumer -> traverseTransitions(dfa, consumer));
    }

    /**
     * Exports a non-deterministic finite automaton.
     *
     * @param nfa the automaton to draw
     * @return a TikZ picture preserving all branches
     */
    public static String toTikz(NFA nfa) {
        return render(nfa, consumer -> traverseTransitions(nfa, consumer));
    }

    /**
     * Exports an epsilon-NFA, labeling empty moves with {@code \varepsilon}.
     *
     * @param enfa the automaton to draw
     * @return a TikZ picture including epsilon transitions
     */
    public static String toTikz(ENFA enfa) {
        return render(enfa, consumer -> traverseTransitions(enfa, consumer));
    }

    private record Edge(int from, int to) {}

    private static String render(Automaton automaton, Consumer<TransitionConsumer> traverse) {
        State initial = automaton.getInitialState();
        List<State> states =
                automaton.getStates().stream()
                        .sorted(
                                Comparator.comparing((State state) -> !state.equals(initial))
                                        .thenComparing(
                                                State::getName,
                                                Comparator.nullsFirst(Comparator.naturalOrder())))
                        .toList();
        StringBuilder picture =
                new StringBuilder(
                        "\\begin{tikzpicture}[shorten >=1pt, node distance=2cm, on grid, auto]\n");

        // Keep node references independent of the text displayed inside each node.
        Map<State, Integer> ids = new HashMap<>();
        for (int i = 0; i < states.size(); i++) {
            State state = states.get(i);
            ids.put(state, i);
            picture.append("  \\node[state");
            if (state.equals(initial)) picture.append(",initial");
            if (state.isFinal()) picture.append(",accepting");
            picture.append("] (s")
                    .append(i)
                    .append(") at ")
                    .append(position(i, states.size()))
                    .append(" {")
                    .append(escape(Objects.toString(state.getName(), "")))
                    .append("};\n");
        }

        Map<Edge, Set<String>> edges =
                new TreeMap<>(Comparator.comparingInt(Edge::from).thenComparingInt(Edge::to));
        traverse.accept(
                (source, label, target) ->
                        edges.computeIfAbsent(
                                        new Edge(ids.get(source), ids.get(target)),
                                        key -> new TreeSet<>())
                                .add(label));

        edges.forEach(
                (edge, labels) -> {
                    picture.append("  \\path[->] (s").append(edge.from()).append(") edge");
                    if (edge.from() == edge.to()) {
                        picture.append(
                                edge.from() <= states.size() / 2 ? "[loop above]" : "[loop below]");
                    } else if (edges.containsKey(new Edge(edge.to(), edge.from()))) {
                        picture.append("[bend left]");
                    }
                    picture.append(" node {")
                            .append(
                                    labels.stream()
                                            .map(TikzExporter::escape)
                                            .collect(Collectors.joining(", ")))
                            .append("} (s")
                            .append(edge.to())
                            .append(");\n");
                });
        return picture.append("\\end{tikzpicture}\n").toString();
    }

    // Place the initial state on the left, with the remaining states clockwise around a circle.
    private static String position(int index, int count) {
        if (count == 1) return "(0,0)";
        double angle = 180.0 - 360.0 * index / count;
        return String.format(Locale.ROOT, "(%.2f:%.2fcm)", angle, Math.max(1.5, count * 0.5));
    }

    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '#', '$', '%', '&', '_', '{', '}' -> escaped.append('\\').append(c);
                case '\\' -> escaped.append("\\textbackslash{}");
                case '^' -> escaped.append("\\textasciicircum{}");
                case '~' -> escaped.append("\\textasciitilde{}");
                case '<' -> escaped.append("\\textless{}");
                case '>' -> escaped.append("\\textgreater{}");
                case '|' -> escaped.append("\\textbar{}");
                case 'ε' -> escaped.append("$\\varepsilon$");
                case '⊥' -> escaped.append("$\\bot$");
                case ' ' -> escaped.append(text.length() == 1 ? "\\textvisiblespace{}" : " ");
                case '\t' -> escaped.append("\\textbackslash{}t");
                case '\n' -> escaped.append("\\textbackslash{}n");
                case '\r' -> escaped.append("\\textbackslash{}r");
                default -> escaped.append(c);
            }
        }
        return escaped.toString();
    }
}
