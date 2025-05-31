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
        String arrayVarName = assignmentNode.get("array");
        Type variableType = typeUtils.getVarType(arrayVarName);

        JmmNode indexNode = assignmentNode.getChild(0);
        JmmNode valueNode = assignmentNode.getChild(1);

        Type indexType = typeUtils.getExprType(indexNode);
        Type valueType = typeUtils.getExprType(valueNode);
        boolean importedMethodReturningInt = false;
        if (valueType.getName().equals("import")) {
            if (valueNode.getKind().equals("MethodCall")) {
                JmmNode receiver = valueNode.getChild(0);
                while (!receiver.getKind().equals("VarRefExpr") && receiver.getChildren().size() > 0) {
                    receiver = receiver.getChild(0);
                }
                if (receiver.getKind().equals("VarRefExpr")) {
                    String recvName = receiver.get("name"); // ex: "ImportedUtil"
                    if (typeUtils.inImports(recvName)) {
                        importedMethodReturningInt = true;
                    }
                }
            }
        }
        if (!(variableType.getName().equals("int") && variableType.isArray())) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignmentNode,
                    "Cannot index a non‐int array: '" + arrayVarName + "' has type " + variableType
            ));
            return null;
        }
        if (!(indexType.getName().equals("int") && !indexType.isArray())) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignmentNode,
                    "Array index must be an integer, but found " + indexType
            ));
            return null;
        }
        if (importedMethodReturningInt) {
            return null;
        }
        if (!(valueType.getName().equals("int") && !valueType.isArray())) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignmentNode,
                    "Cannot assign a non‐int value to int‐array element: found " + valueType
            ));
        }
        return null;
    }

}
