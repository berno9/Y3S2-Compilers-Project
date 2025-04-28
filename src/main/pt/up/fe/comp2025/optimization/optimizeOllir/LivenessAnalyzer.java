package pt.up.fe.comp2025.optimization.optimizeOllir;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;

import java.util.*;

public class LivenessAnalyzer {

    public static class LivenessResult {
        public final Map<Instruction, Set<String>> in = new HashMap<>();
        public final Map<Instruction, Set<String>> out = new HashMap<>();
    }

    public LivenessResult analyze(Method method) {
        List<Instruction> instructions = method.getInstructions();
        Map<Instruction, Set<String>> use = new HashMap<>();
        Map<Instruction, Set<String>> def = new HashMap<>();

        for (Instruction inst : instructions) {
            use.put(inst, computeUse(inst));
            def.put(inst, computeDef(inst));
        }

        LivenessResult result = new LivenessResult();
        for (Instruction inst : instructions) {
            result.in.put(inst, new HashSet<>());
            result.out.put(inst, new HashSet<>());
        }

        boolean changed;
        do {
            changed = false;

            for (int i = instructions.size() - 1; i >= 0; i--) {
                Instruction inst = instructions.get(i);
                Set<String> inOld = new HashSet<>(result.in.get(inst));
                Set<String> outOld = new HashSet<>(result.out.get(inst));

                // OUT[n] = Union of IN[s] for all successors s of n
                Set<String> newOut = new HashSet<>();
                for (Instruction succ : getSuccessors(i, instructions)) {
                    newOut.addAll(result.in.get(succ));
                }
                result.out.put(inst, newOut);

                // IN[n] = USE[n] ∪ (OUT[n] − DEF[n])
                Set<String> newIn = new HashSet<>(use.get(inst));
                Set<String> outMinusDef = new HashSet<>(newOut);
                outMinusDef.removeAll(def.get(inst));
                newIn.addAll(outMinusDef);
                result.in.put(inst, newIn);

                if (!inOld.equals(newIn) || !outOld.equals(newOut)) {
                    changed = true;
                }
            }
        } while (changed);

        return result;
    }

    private Set<String> computeUse(Instruction inst) {
        Set<String> use = new HashSet<>();
        switch (inst.getInstType()) {
            case ASSIGN -> {
                AssignInstruction assign = (AssignInstruction) inst;
                use.addAll(collectVars(assign.getRhs()));
            }
            case BINARYOPER -> {
                BinaryOpInstruction binOp = (BinaryOpInstruction) inst;
                use.addAll(collectVars(binOp.getLeftOperand()));
                use.addAll(collectVars(binOp.getRightOperand()));
            }
            case UNARYOPER -> {
                UnaryOpInstruction unOp = (UnaryOpInstruction) inst;
                use.addAll(collectVars(unOp.getOperand()));
            }
            case CALL -> {
                CallInstruction call = (CallInstruction) inst;
                for (Element arg : call.getOperands()) {
                    use.addAll(collectVars(arg));
                }
            }
            case RETURN -> {
                ReturnInstruction ret = (ReturnInstruction) inst;
                if (ret.hasReturnValue() && ret.getOperand().isPresent()) {
                    use.addAll(collectVars(ret.getOperand().get()));
                }
            }
            default -> {}
        }
        return use;
    }

    public static Set<String> computeDef(Instruction inst) {
        Set<String> def = new HashSet<>();
        if (inst.getInstType() == InstructionType.ASSIGN) {
            AssignInstruction assign = (AssignInstruction) inst;
            Element dest = assign.getDest();
            if (!dest.isLiteral()) {
                def.add(((Operand) dest).getName());
            }
        }
        return def;
    }

    private Set<String> collectVars(Element elem) {
        Set<String> vars = new HashSet<>();
        if (!elem.isLiteral() && elem instanceof Operand) {
            vars.add(((Operand) elem).getName());
        }
        return vars;
    }

    private Set<String> collectVars(Instruction inst) {
        return computeUse(inst); // reuse use logic for sub-expressions
    }

    private List<Instruction> getSuccessors(int index, List<Instruction> instructions) {
        List<Instruction> successors = new ArrayList<>();

        Instruction inst = instructions.get(index);
        if (inst.getInstType() == InstructionType.BRANCH) {
            // Simplified: fallthrough + branch target (we'd need actual labels to be precise)
            if (index + 1 < instructions.size()) {
                successors.add(instructions.get(index + 1));
            }
        } else if (index + 1 < instructions.size()) {
            successors.add(instructions.get(index + 1));
        }

        return successors;
    }
}
