package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.utils.ReportUtils;

import java.util.List;
import java.util.Objects;

import static pt.up.fe.comp2025.ast.Kind.EXPR;
import static pt.up.fe.comp2025.ast.Kind.RETURN_STMT;
import static pt.up.fe.comp2025.ast.TypeUtils.areDifferentTypes;

public class ReturnVisitor extends AnalysisVisitor {

    @Override
    protected void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::checkReturnType);
    }

    private Void checkReturnType(JmmNode method, SymbolTable symbolTable) {
        String currentMethod = method.get("funcName");
        TypeUtils typeUtils = new TypeUtils(currentMethod, symbolTable);
        Type expectedReturn = symbolTable.getReturnType(currentMethod);
        List<JmmNode> exprs = method.getChildren(RETURN_STMT);
        if (!exprs.isEmpty()) {
            JmmNode expr = exprs.getFirst().getChild(0);
            Type currentReturn;
            switch (expr.getKind()) {
                case "MethodCall":
                    // method works if variable is imported
                    Type variableType = typeUtils.getExprType(expr.getChild(0));
                    boolean methodInClass = symbolTable.getMethods().contains(expr.get("method"));
                    if (typeUtils.inImports(variableType.getName()) && !methodInClass) {
                        return null;
                    }
                    // expected return type and current must be the same
                    String calledMethod = expr.get("method");
                    currentReturn = symbolTable.getReturnType(calledMethod);
                    if (currentReturn == null) // If method is not defined in the class, assume it's imported.
                        return null;           // Validity check for imported methods is done someplace else.
                    if (!Objects.equals(expectedReturn.getName(), currentReturn.getName())) {
                        addReport(ReportUtils.buildErrorReport(
                                Stage.SEMANTIC,
                                method,
                                "Return type of method '" + method + "' is not '" + expectedReturn.getName() + "'"
                        ));
                    }
                default:
                    currentReturn = typeUtils.getExprType(expr);
                    if (areDifferentTypes(currentReturn, expectedReturn)) {
                        addReport(ReportUtils.buildErrorReport(
                                Stage.SEMANTIC,
                                method,
                                "Return type of method '" + method + "' is not '" + expectedReturn.getName() + "'"
                        ));
                    }
            }
        }
        return null;
    }


}
