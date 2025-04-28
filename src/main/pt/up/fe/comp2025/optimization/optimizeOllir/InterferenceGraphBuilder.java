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

        public void addNode(String node) {
            graph.putIfAbsent(node, new HashSet<>());
        }

        public void addEdge(String a, String b) {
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
        List<Instruction> instructions = new ArrayList<>(liveness.out.keySet());

        // Add all variables to the graph
        for (Instruction inst : instructions) {
            for (String var : liveness.in.get(inst)) {
                graph.addNode(var);
            }
            for (String var : liveness.out.get(inst)) {
                graph.addNode(var);
            }
            for (String var : computeDef(inst)) {
                graph.addNode(var);
            }
        }

        // Add 'this' and method parameters
        Set<String> paramsAndThis = new HashSet<>();
        if (!method.isStaticMethod() && method.getVarTable().containsKey("this")) {
            graph.addNode("this");
            paramsAndThis.add("this");
        }

        for (Element param : method.getParams()) {
            if (param instanceof Operand) {
                String paramName = ((Operand) param).getName();
                graph.addNode(paramName);
                paramsAndThis.add(paramName);
            }
        }

        // Add interference edges based on liveness
        for (Instruction inst : instructions) {
            Set<String> liveAtPoint = new HashSet<>(liveness.in.get(inst));
            Set<String> defs = computeDef(inst);

            // Add all parameters to the live set at every instruction
            // This ensures they interfere with all variables defined anywhere in the method
            liveAtPoint.addAll(paramsAndThis);

            for (String defVar : defs) {
                for (String liveVar : liveAtPoint) {
                    if (!defVar.equals(liveVar)) {
                        graph.addEdge(defVar, liveVar);
                    }
                }
            }
        }

        // Make parameters interfere with each other
        for (String var1 : paramsAndThis) {
            for (String var2 : paramsAndThis) {
                if (!var1.equals(var2)) {
                    graph.addEdge(var1, var2);
                }
            }
        }

        return graph;
    }
}
