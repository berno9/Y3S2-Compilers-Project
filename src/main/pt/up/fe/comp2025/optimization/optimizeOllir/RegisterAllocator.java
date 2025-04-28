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
        int nextRegister = 0;

        // Allocate "this" parameter to register 0 if it exists
        if (!method.isStaticMethod() && method.getVarTable().containsKey("this")) {
            allocation.put("this", nextRegister++);
        }

        // Allocate registers for method parameters
        for (Element param : method.getParams()) {
            if (param instanceof Operand) {
                String paramName = ((Operand) param).getName();
                if (!paramName.equals("this") && !allocation.containsKey(paramName)) {
                    allocation.put(paramName, nextRegister++);
                }
            }
        }

        // Allocate registers for local variables using graph coloring
        List<String> localVars = new ArrayList<>();
        for (String var : interferenceGraph.keySet()) {
            // Skip variables that already have allocations (this and parameters)
            if (!allocation.containsKey(var)) {
                localVars.add(var);
            }
        }

        // Sort local variables by degree (most constrained first)
        localVars.sort((v1, v2) ->
                Integer.compare(interferenceGraph.get(v2).size(), interferenceGraph.get(v1).size()));

        for (String var : localVars) {
            Set<Integer> forbidden = new HashSet<>();

            // Check what registers are used by neighbors
            for (String neighbor : interferenceGraph.get(var)) {
                if (allocation.containsKey(neighbor)) {
                    forbidden.add(allocation.get(neighbor));
                }
            }

            // Find the lowest available register
            int reg = 0;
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
