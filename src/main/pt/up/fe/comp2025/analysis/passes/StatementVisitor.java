package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.utils.ReportUtils;

import java.util.Objects;

import static pt.up.fe.comp2025.ast.TypeUtils.*;

public class StatementVisitor extends AnalysisVisitor {
    TypeUtils typeUtils;

    @Override
    protected void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::getMethodName);
        addVisit(Kind.IF_ELSE_STMT, this::checkConditionStmt);
        addVisit(Kind.WHILE_STMT, this::checkConditionStmt);
        addVisit(Kind.ASSIGN_STMT, this::checkAssignment);
        addVisit(Kind.ARRAY_ASSIGN, this::checkArrayAssignment);
    }

    private Void getMethodName(JmmNode method, SymbolTable symbolTable) {
        String currentMethod = method.get("funcName");
        typeUtils = new TypeUtils(currentMethod, symbolTable);
        if (Objects.equals(method.getKind(), "MainMethod") &&
                !Objects.equals(method.get("funcName"), "main")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    method,
                    "Syntax error in main method: " + method.get("funcName")
            ));
        }
        return null;
    }

    private Void checkConditionStmt(JmmNode stmtNode, SymbolTable symbolTable) {
        if (stmtNode.hasAttribute("ifKeyword") && stmtNode.hasAttribute("elseKeyword")) {
            String ifKeyword = stmtNode.get("ifKeyword");
            String elseKeyword = stmtNode.get("elseKeyword");
            if (!Objects.equals(ifKeyword, "if") && !Objects.equals(elseKeyword, "else")) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        stmtNode,
                        "Syntax error in condition keywords: " + ifKeyword + " and " + elseKeyword
                ));
            }
        } else if (stmtNode.hasAttribute("whileKeyword")) {
            String whileKeyword = stmtNode.get("whileKeyword");
            if (!Objects.equals(whileKeyword, "while")) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        stmtNode,
                        "Syntax error: " + whileKeyword));
            }
        }
        Type conditionType = typeUtils.getExprType(stmtNode.getChild(0));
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
        Type variableType = typeUtils.getVarType(variable);
        // Get right hand side type
        Type exprType = typeUtils.getExprType(expression);

        boolean extendsRule = Objects.equals(exprType.getName(), symbolTable.getClassName()) &&
                Objects.equals(variableType.getName(), symbolTable.getSuper());

        boolean importRule = typeUtils.inImports(exprType.getName()) ||
                Objects.equals(exprType.getName(), "import");

        // Both sides must be of the same type
        if (areDifferentTypes(variableType, exprType) && !extendsRule && !importRule) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignStmtNode,
                    "Assignment of '" + variable + "' is not of type '" + exprType + "'"
            ));
        }
        return null;
    }
    private Void checkArrayAssignment(JmmNode assignmentNode, SymbolTable symbolTable) {
        Type variableType = typeUtils.getVarType(assignmentNode.get("array"));
        Type indexType = typeUtils.getExprType(assignmentNode.getChild(0));
        Type exprType = typeUtils.getExprType(assignmentNode.getChild(1));

        if(!(variableType.getName().equals("int") && variableType.isArray()) ||
            !(indexType.getName().equals("int") && !indexType.isArray()) ||
            !(exprType.getName().equals("int") && !exprType.isArray())) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignmentNode,
                    "Element of array not accessed properly."
            ));
        }
        return null;

    }
}
