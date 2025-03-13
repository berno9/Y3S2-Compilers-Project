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
            String calledMethod = exprs.getFirst().get("method");
            if (Objects.equals(exprs.getFirst().getKind(), "MethodCall")) {
                Type currentReturn = symbolTable.getReturnType(calledMethod);
                if (!Objects.equals(expectedReturn.getName(), currentReturn.getName())) {
                    addReport(ReportUtils.buildErrorReport(
                            Stage.SEMANTIC,
                            method,
                            "Return type of method '" + method + "' is not equal to '" + expectedReturn.getName() + "'"
                    ));
                }
            }
        }
        return null;
    }


}
