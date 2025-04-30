package pt.up.fe.comp2025.optimization.optimizeOllir;

import org.specs.comp.ollir.Element;
import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Operand;
import org.specs.comp.ollir.inst.Instruction;
import pt.up.fe.comp2025.optimization.optimizeOllir.LivenessAnalyzer.LivenessResult;

import java.util.*;

import static pt.up.fe.comp2025.optimization.optimizeOllir.LivenessAnalyzer.computeDef;

public class InterferenceGraphBuilder {

    public static class InterferenceGraph {
        public final Map<String, Set<String>> graph = new HashMap<>();
        //public final Map<String, Set<String>> replacements = new HashMap<>();

        public void addNode(String node) {
            graph.putIfAbsent(node, new HashSet<>());
        }

        public void addEdge(String a, String b) {
            if (a.equals(b)) return;
            addNode(a);
            addNode(b);
            graph.get(a).add(b);
            graph.get(b).add(a);
        }

        public int getSize() {
            return graph.size();
        }

        public Set<String> getNeighbors(String var) {
            return graph.getOrDefault(var, Collections.emptySet());
        }

        public Set<String> getAllVars() {
            return graph.keySet();
        }

        public void print() {
            System.out.println("Interference Graph:");
            for (var entry : graph.entrySet()) {
                System.out.println(entry.getKey() + " -> " + entry.getValue());
            }
        }
    }

    public InterferenceGraph build(LivenessResult liveness, Method method) {
        InterferenceGraph graph = new InterferenceGraph();

        for (Instruction inst : method.getInstructions()) {
            Set<String> def = computeDef(inst);
            Set<String> liveOut = liveness.out.get(inst);

            for (String d : def) {
                graph.addNode(d);
                for (String l : liveOut) {
                    if (!d.equals(l)) {
                        graph.addEdge(d, l);
                    }
                }
            }
        }
        return graph;
    }

}
