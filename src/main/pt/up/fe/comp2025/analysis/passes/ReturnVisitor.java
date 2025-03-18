package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.utils.ReportUtils;

import java.util.List;
import java.util.Objects;

import static pt.up.fe.comp2025.ast.Kind.EXPR;
import static pt.up.fe.comp2025.ast.TypeUtils.getExpressionType;

public class ReturnVisitor extends AnalysisVisitor {

    @Override
    protected void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::checkReturnType);
    }

    private Void checkReturnType(JmmNode method, SymbolTable symbolTable) {
        String currentMethod = method.get("funcName");
        Type expectedReturn = symbolTable.getReturnType(currentMethod);
        List<JmmNode> exprs = method.getChildren(EXPR);

        if (!exprs.isEmpty()) {
            JmmNode expr = exprs.getFirst();
            System.out.println("Expr: " + expr);
            Type currentReturn = null; // Ensure we always initialize this

            switch (expr.getKind()) {
                case "MethodCall":
                    String calledMethod = expr.get("method");
                    currentReturn = symbolTable.getReturnType(calledMethod);
                    if (currentReturn == null) {
                        System.out.println("⚠️ Method '" + calledMethod + "' has no return type. Assuming 'int'.");
                        currentReturn = new Type("int", false);
                    }

                    if (!Objects.equals(expectedReturn.getName(), currentReturn.getName())) {
                        addReport(ReportUtils.buildErrorReport(
                                Stage.SEMANTIC,
                                method,
                                "Return type of method '" + currentMethod + "' is not '" + expectedReturn.getName() + "'"
                        ));
                    }
                    break;

                case "VarRefExpr":
                    currentReturn = getExpressionType(expr, currentMethod, symbolTable);

                    if (!Objects.equals(expectedReturn.getName(), currentReturn.getName())) {
                        addReport(ReportUtils.buildErrorReport(
                                Stage.SEMANTIC,
                                method,
                                "Return type of method '" + currentMethod + "' is not '" + expectedReturn.getName() + "'"
                        ));
                    }
                    break;
            }
        }
        return null;
    }



}
