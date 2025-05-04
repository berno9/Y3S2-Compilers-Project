package pt.up.fe.comp2025.optimization.optimizeOllir;

import org.specs.comp.ollir.Element;
import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Operand;

import java.util.*;

public class RegisterAllocator {
    public static class AllocationResult {
        public final Map<String, Integer> varToRegister = new HashMap<>();
        public final int totalRegisters;

        public AllocationResult(Map<String, Integer> map, int total) {
            varToRegister.putAll(map);
            this.totalRegisters = total;
        }
    }

    public AllocationResult allocate(Map<String, Set<String>> interferenceGraph, int maxRegisters, Method method) {
        Map<String, Integer> allocation = new HashMap<>();
        // Allocate registers for local variables using graph coloring
        List<String> localVars = new ArrayList<>(interferenceGraph.keySet());
        // Sort local variables by degree (most constrained first)
        localVars.sort((v1, v2) ->
                Integer.compare(interferenceGraph.get(v2).size(), interferenceGraph.get(v1).size()));

        for (String var : localVars) {
            Set<Integer> forbidden = new HashSet<>();
            for (String neighbor : interferenceGraph.get(var)) {
                if (allocation.containsKey(neighbor)) {
                    forbidden.add(allocation.get(neighbor));
                }
            }
            // Find the lowest available register
            int reg = method.getVarTable().size() - localVars.size(); // method.getParams().size() + 1;
            while (forbidden.contains(reg)) {
                reg++;
            }

            if (maxRegisters > 0 && reg >= maxRegisters) {
                //throw new RuntimeException("Cannot allocate with only " + maxRegisters +
                  //      " registers, need more!");
            }

            allocation.put(var, reg);
        }

        int totalRegs = allocation.isEmpty() ? 0 :
                Collections.max(allocation.values()) + 1;

        return new AllocationResult(allocation, totalRegs);
    }
}
