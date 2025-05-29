package pt.up.fe.comp2025.optimization;

import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.inst.Instruction;
import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2025.CompilerConfig;
import pt.up.fe.comp2025.optimization.optimizeAST.*;
import pt.up.fe.comp2025.optimization.optimizeOllir.InterferenceGraphBuilder;
import pt.up.fe.comp2025.optimization.optimizeOllir.LivenessAnalyzer;
import pt.up.fe.comp2025.optimization.optimizeOllir.RegisterAllocator;


import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;

public class JmmOptimizationImpl implements JmmOptimization {

    @Override
    public OllirResult toOllir(JmmSemanticsResult semanticsResult) {

        // Create visitor that will generate the OLLIR code
        var visitor = new OllirGeneratorVisitor(semanticsResult.getSymbolTable());

        // Visit the AST and obtain OLLIR code
        var ollirCode = visitor.visit(semanticsResult.getRootNode());

        //System.out.println("\nOLLIR:\n\n" + ollirCode);

        return new OllirResult(semanticsResult, ollirCode, Collections.emptyList());
    }

    @Override
    public JmmSemanticsResult optimize(JmmSemanticsResult semanticsResult) {
        if (CompilerConfig.getOptimize(semanticsResult.getConfig())) {
            AtomicBoolean changed = new AtomicBoolean(true);
            while (changed.get()) {
                changed.set(false);
                new ForwardPropagator(changed).visit(semanticsResult.getRootNode());
                new ConstantPropagator(changed).visit(semanticsResult.getRootNode());
                new BinaryPropagator(changed).visit(semanticsResult.getRootNode());
            }
        }

        // System.out.println("AST: " + semanticsResult.getRootNode().toTree()); // show AST after optimizations
        return semanticsResult;
    }

    @Override
    public OllirResult optimize(OllirResult ollirResult) {
        var ollir = ollirResult.getOllirClass();
        var config = ollirResult.getConfig();

        // Check if the config has "-r" option
        if (!config.containsKey("registerAllocation")) {
            return ollirResult;
        }

        int registerOption = Integer.parseInt(config.get("registerAllocation"));

        for (Method method : ollir.getMethods()) {
            if (method.isConstructMethod()) continue; // Skip constructors
            method.buildCFG();
            method.buildVarTable();
            // Analyze liveness
            var livenessAnalyzer = new LivenessAnalyzer();
            var livenessResult = livenessAnalyzer.analyze(method);
            // Build interference graph
            var interferenceBuilder = new InterferenceGraphBuilder();
            var interferenceGraph = interferenceBuilder.build(livenessResult, method);
            // Handle specifications
            int maxRegisters;
            if (registerOption == -1) {
                maxRegisters = interferenceGraph.getSize(); // one reg per var
            } else if (registerOption == 0) {
                maxRegisters = Integer.MAX_VALUE; // minimize
            } else {
                maxRegisters = registerOption;
            }
            // Allocate registers
            var allocator = new RegisterAllocator();
            var allocation = allocator.allocate(interferenceGraph.graph, maxRegisters, method);
            // Update method's variable table
            for (var entry : allocation.varToRegister.entrySet()) {
                var varName = entry.getKey();
                var regNum = entry.getValue();
                if (method.getVarTable().containsKey(varName)) {
                    method.getVarTable().get(varName).setVirtualReg(regNum);
                }
            }
            // debugVarTable(livenessResult, interferenceGraph, allocation, method);
        }

        return ollirResult;
    }

    public void debugVarTable(LivenessAnalyzer.LivenessResult livenessResult,
            InterferenceGraphBuilder.InterferenceGraph graph,
                              RegisterAllocator.AllocationResult allocation, Method method) {
        /*for (Instruction inst : method.getInstructions()) {
            System.out.println("For instruction: " + inst);
            System.out.println("Liveness in: " + livenessResult.in.get(inst));
            System.out.println("Liveness out: " + livenessResult.out.get(inst));
        }
        System.out.println("\nRegister Allocation:");
        for (var entry : allocation.varToRegister.entrySet()) {
            System.out.println("Variable " + entry.getKey() + " -> Register " + entry.getValue());
        }
        System.out.println("Total registers used: " + allocation.totalRegisters);*/
        graph.print();
        System.out.println("\nRegister Allocation on the var table:");
        for (var entry : method.getVarTable().entrySet()) {
            System.out.println("Variable " + entry.getKey() + " -> Register " + entry.getValue().getVirtualReg());
        }
    }

}
