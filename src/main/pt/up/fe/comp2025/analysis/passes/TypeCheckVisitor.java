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

/**
 * Ensures valid operations.
 * **/
public class TypeCheckVisitor extends AnalysisVisitor {

    private String currentMethod;

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::getMethodName);
        addVisit(Kind.NEGATION, this::checkNegation);
        addVisit(Kind.BINARY_EXPR, this::checkBinaryExpr);
        addVisit(Kind.COND_STMT, this::checkConditionStmt);
        addVisit(Kind.ASSIGN_STMT, this::checkAssignment);
        //addVisit(Kind.ARRAY_ASSIGN, this::checkArrayAssignment);
        addVisit(Kind.ARRAY_ACCESS, this::checkArrayAccessExpr);
        addVisit(Kind.NEW_INT_ARRAY, this::checkNewArrayExpr);
        addVisit(Kind.ARRAY_INITIALIZER, this::checkArrayInitializerExpr);
    }

    private Void getMethodName(JmmNode method, SymbolTable symbolTable) {
        currentMethod = method.get("funcName");
        return null;
    }

    private Void checkNegation(JmmNode negExprNode, SymbolTable symbolTable) {
        Type type = getExpressionType(negExprNode.getChild(0),currentMethod, symbolTable);
        if (type == null) {
            throw new RuntimeException("Type not handled in getExpressionType.");
        }
        if (!Objects.equals(type.getName(), "boolean")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    negExprNode,
                    "Can't negate a non-boolean value: " + type
            ));
        }
        return null;
    }

    private Void checkBinaryExpr(JmmNode exprNode, SymbolTable symbolTable) {
        String op = exprNode.get("op");
        Type left = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable);
        Type right = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable);

        if (left == null || right == null) {
            throw new RuntimeException("Type not handled in getExpressionType.");
        }

        String leftName = left.getName();
        String rightName = right.getName();
        if (areDifferentTypes(left, right)) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Type mismatch between " + leftName + " and " + rightName + "."
            ));
        }

        if (List.of("+", "-", "*", "/", "<", ">").contains(op)) {
            boolean errorInt = Objects.equals(leftName, "int") && !Objects.equals(rightName, "int") || Objects.equals(rightName, "int") && !Objects.equals(leftName, "int");
            //boolean errorString = Objects.equals(leftName, "String") && !Objects.equals(rightName, "String") || Objects.equals(rightName, "String") && !Objects.equals(leftName, "String");
            if (errorInt) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        exprNode,
                        "Invalid operands for '" + op + "': " + leftName + " and " + rightName + ". Expected both to be 'int' or 'String'."
                ));
            }
        } else if (List.of("&&", "||").contains(op)) {
            if (!Objects.equals(leftName, "boolean") || !Objects.equals(rightName, "boolean")) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        exprNode,
                        "Invalid operands for '" + op + "': " + leftName + " and " + rightName + ". Expected both to be 'boolean'."
                ));
            }
        }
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

        // Both sides must be of the same type
        if (areDifferentTypes(variableType, exprType)) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignStmtNode,
                    "Assignment of '" + variable + "' is not of type '" + exprType + "'"
            ));
        }
        return null;
    }

    /*private Void checkArrayAssignment(JmmNode assignStmtNode, SymbolTable symbolTable) {
        String arrayName = assignStmtNode.get("array");
        String indexType = getExpressionType(assignStmtNode.getChild(0), currentMethod, symbolTable).getName();
        String valueType = getExpressionType(assignStmtNode.getChild(1), currentMethod, symbolTable).getName();

        // array must have been initialized first
        Type arrayType = getVariableType(arrayName, currentMethod, symbolTable);
        if (arrayType == null) {  // in case it wasn't initialized - redundant, done by UndeclaredVariable
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignStmtNode,
                    "Variable '" + arrayName + "' not initialized in '" + currentMethod + "'."
            ));
        }
        if (arrayType != null && !arrayType.isArray()) {  // if it's not an array
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignStmtNode,
                    "Variable '" + arrayName + "is not an array."
            ));
        }
        // Index and value must be of type int
        if (!Objects.equals(indexType, "int") && !Objects.equals(valueType, "int")) {
            addReport(ReportUtils.buildErrorReport(
               Stage.SEMANTIC,
               assignStmtNode,
               "Index and corresponding assignment must be of type int. Current type: " + indexType
            ));
        }

        return null;
    }*/

    private Void checkArrayAccessExpr(JmmNode exprNode, SymbolTable symbolTable) {
        Type arrayType = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable); // VarRefExpr (int, true)
        Type indexType = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable); // (int, false)

        if (arrayType == null || indexType == null) {
            throw new RuntimeException("Type not handled in getExpressionType.");
        }
        // check whether it is of int array type
        if (!Objects.equals(arrayType.getName(), "int") || !arrayType.isArray()) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Tried to index a non-array variable: " + arrayType.getName()
            ));
        }
        if (!Objects.equals(indexType.getName(), "int")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Index of array must be an integer: " + indexType.getName()
            ));
        }
        return null;
    }

    private Void checkNewArrayExpr(JmmNode newExprNode, SymbolTable symbolTable) {
        Type sizeExprType = getExpressionType(newExprNode.getChild(0), currentMethod, symbolTable);

        if (sizeExprType.getName().equals("int")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    newExprNode,
                    "Initializer of array must be an integer and not: " + sizeExprType.getName()
            ));
        }
        return null;
    }

    private Void checkArrayInitializerExpr(JmmNode exprNode, SymbolTable symbolTable) {
        boolean allInt = exprNode.getChildren().stream()
                .allMatch(child ->
                        getExpressionType(child, currentMethod, symbolTable).getName().equals("int"));
        if (!allInt) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Array elements must all be integers."
            ));
        }
        return null;
    }
}
