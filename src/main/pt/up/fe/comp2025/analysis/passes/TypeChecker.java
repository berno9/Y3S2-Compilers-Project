package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;

/**
 * Ensures valid operations.
 * **/
public class TypeChecker extends AnalysisVisitor {

    @Override
    public void buildVisitor() {
        addVisit(Kind.BINARY_EXPR, this::checkBinaryExpr);
    }

    private Void checkBinaryExpr(JmmNode node, SymbolTable symbolTable) {


        return null;
    }

    private String getExpressionType(JmmNode node, SymbolTable symbolTable) {
        /*switch (node.getKind()) {
            case "INTEGER_LITERAL":
                return "int";
            case
        }*/
        return "";
    }
}
