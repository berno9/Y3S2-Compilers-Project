package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2025.CompilerConfig;
import pt.up.fe.comp2025.optimization.optimize.BinaryPropagator;
import pt.up.fe.comp2025.optimization.optimize.ConstantPropagator;
import pt.up.fe.comp2025.optimization.optimize.ForwardPropagator;


import java.sql.SQLOutput;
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

        //TODO: Do your OLLIR-based optimizations here

        return ollirResult;
    }


}
