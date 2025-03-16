package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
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

import static pt.up.fe.comp2025.ast.TypeUtils.*;

public class StatementVisitor extends AnalysisVisitor {
    private String currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::getMethodName);
        addVisit(Kind.IF_ELSE_STMT, this::checkConditionStmt);
        addVisit(Kind.WHILE_STMT, this::checkConditionStmt);
        addVisit(Kind.ASSIGN_STMT, this::checkAssignment);
    }

    private Void getMethodName(JmmNode method, SymbolTable symbolTable) {
        currentMethod = method.get("funcName");
        return null;
    }

    private Void checkConditionStmt(JmmNode stmtNode, SymbolTable symbolTable) {
        Type conditionType = getExpressionType(stmtNode.getChild(0), currentMethod, symbolTable);
        if (conditionType == null) {
            throw new RuntimeException("Type not handled in getExpressionType.");
        }
        if (!Objects.equals(conditionType.getName(), "boolean")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    stmtNode,
                    "Condition in statement must be boolean." + conditionType.getName()
            ));
        }
        return null;
    }

    private Void checkAssignment(JmmNode assignStmtNode, SymbolTable symbolTable) {
        String variable = assignStmtNode.get("variable");
        JmmNode expression = assignStmtNode.getChild(0);

        // Get left hand side type
        Type variableType = getVariableType(variable, currentMethod, symbolTable);
        // Get right hand side type
        Type exprType = getExpressionType(expression, currentMethod, symbolTable);

        if (expression.getKind().equals("ArrayInitializer")) {
            // Reject if assigned to a non-array variable (e.g., `int a = [10, 20];`)
            if (!variableType.isArray()) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        assignStmtNode,
                        "Type Mismatch: Cannot assign an array initializer to a non-array variable '" + variable + "'."
                ));
                return null;
            }
        }


        // Both sides must be of the same type
        //Allow assigning `int[]` from varargs to `int` if indexing is present
        if (exprType.isArray() && Objects.equals(variableType.getName(), exprType.getName()) && !variableType.isArray()) {
            return null; //Allow `int[]` from varargs to be assigned when indexed
        }

        boolean extendsRule = Objects.equals(exprType.getName(), symbolTable.getClassName()) &&
                Objects.equals(variableType.getName(), symbolTable.getSuper());
        boolean importRule = symbolTable.getImports().contains(exprType.getName());

        //Allow assignment if types match, if superclass relationship exists, or if imported
        if (!Objects.equals(variableType.getName(), exprType.getName()) && !extendsRule && !importRule) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignStmtNode,
                    "Assignment of '" + variable + "' is not of type '" + exprType + "'"
            ));
        }


        return null;
    }
}
