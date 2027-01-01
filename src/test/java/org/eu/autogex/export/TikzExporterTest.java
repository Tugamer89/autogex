package org.eu.autogex.export;

import static org.junit.jupiter.api.Assertions.*;

import org.eu.autogex.models.DFA;
import org.eu.autogex.models.ENFA;
import org.eu.autogex.models.NFA;
import org.junit.jupiter.api.Test;

class TikzExporterTest {

    @Test
    void mergesParallelEdgesAndSeparatesOppositeDirections() {
        DFA dfa =
                new DFA.Builder()
                        .addState("end", true)
                        .addState("start", false)
                        .setInitialState("start")
                        .addTransition("start", 'b', "end")
                        .addTransition("start", 'a', "end")
                        .addTransition("end", 'b', "start")
                        .build();

        assertEquals(
                """
                \\begin{tikzpicture}[shorten >=1pt, node distance=2cm, on grid, auto]
                  \\node[state,initial] (s0) at (180.00:1.50cm) {start};
                  \\node[state,accepting] (s1) at (0.00:1.50cm) {end};
                  \\path[->] (s0) edge[bend left] node {a, b} (s1);
                  \\path[->] (s1) edge[bend left] node {b} (s0);
                \\end{tikzpicture}
                """,
                TikzExporter.toTikz(dfa));
    }

    @Test
    void preservesBranchesAndAnIsolatedStateInEitherInsertionOrder() {
        NFA first =
                new NFA.Builder()
                        .addState("q_1", true)
                        .addState("q-1", false)
                        .addState("unused", false)
                        .setInitialState("q_1")
                        .addTransition("q_1", 'a', "q_1")
                        .addTransition("q_1", 'a', "q-1")
                        .addTransition("q-1", 'b', "q-1")
                        .build();
        NFA second =
                new NFA.Builder()
                        .addState("unused", false)
                        .addState("q-1", false)
                        .addState("q_1", true)
                        .setInitialState("q_1")
                        .addTransition("q-1", 'b', "q-1")
                        .addTransition("q_1", 'a', "q-1")
                        .addTransition("q_1", 'a', "q_1")
                        .build();

        String picture = TikzExporter.toTikz(first);
        assertEquals(picture, TikzExporter.toTikz(second));
        assertTrue(
                picture.contains(
                        "\\node[state,initial,accepting] (s0) at (180.00:1.50cm) {q\\_1};"));
        assertTrue(picture.contains("\\node[state] (s1) at (60.00:1.50cm) {q-1};"));
        assertTrue(picture.contains("\\node[state] (s2) at (-60.00:1.50cm) {unused};"));
        assertTrue(picture.contains("(s0) edge[loop above] node {a} (s0);"));
        assertTrue(picture.contains("(s0) edge node {a} (s1);"));
        assertTrue(picture.contains("(s1) edge[loop above] node {b} (s1);"));
    }

    @Test
    void groupsEpsilonAndEscapedLabelsOnTheSameEdge() {
        ENFA enfa =
                new ENFA.Builder()
                        .addState("A", false)
                        .addState("B", true)
                        .setInitialState("A")
                        .addEpsilonTransition("A", "B")
                        .addTransition("A", '_', "B")
                        .addTransition("A", '%', "B")
                        .build();

        String picture = TikzExporter.toTikz(enfa);
        assertTrue(picture.contains("(s0) edge node {\\%, \\_, $\\varepsilon$} (s1);"));
        assertEquals(1, picture.lines().filter(line -> line.contains("\\path")).count());
    }

    @Test
    void escapesTextWithoutInterpretingItAsNodeSyntaxOrLatex() {
        String name = "a) [x]\\#$%{&}_^~<>|⊥";
        DFA dfa =
                new DFA.Builder()
                        .addState(name, true)
                        .setInitialState(name)
                        .addTransition(name, '\\', name)
                        .build();

        String picture = TikzExporter.toTikz(dfa);
        assertTrue(
                picture.contains(
                        "{a) [x]\\textbackslash{}\\#\\$\\%\\{\\&\\}\\_"
                                + "\\textasciicircum{}\\textasciitilde{}\\textless{}\\textgreater{}\\textbar{}$\\bot$};"));
        assertTrue(picture.contains("(s0) edge[loop above] node {\\textbackslash{}} (s0);"));
    }

    @Test
    void keepsWhitespaceSymbolsVisibleAndLoopsOutsideTheCircle() {
        DFA dfa =
                new DFA.Builder()
                        .addState("left side", false)
                        .addState("top", false)
                        .addState("z", true)
                        .setInitialState("left side")
                        .addTransition("z", ' ', "z")
                        .addTransition("z", '\n', "z")
                        .addTransition("z", '\t', "z")
                        .addTransition("z", '\r', "z")
                        .build();

        String picture = TikzExporter.toTikz(dfa);
        assertTrue(picture.contains("{left side};"));
        assertTrue(
                picture.contains(
                        "(s2) edge[loop below] node {\\textbackslash{}t, "
                                + "\\textbackslash{}n, \\textbackslash{}r, \\textvisiblespace{}} (s2);"));
    }

    @Test
    void emitsOneNodeAndNoPathWhenThereAreNoTransitions() {
        DFA dfa = new DFA.Builder().addState("only", false).setInitialState("only").build();

        String picture = TikzExporter.toTikz(dfa);
        assertTrue(picture.contains("\\node[state,initial] (s0) at (0,0) {only};"));
        assertFalse(picture.contains("\\path"));
    }
}
