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

import static pt.up.fe.comp2025.ast.TypeUtils.getExpressionType;
import static pt.up.fe.comp2025.ast.TypeUtils.getVariableType;

/**
 * Ensures valid operations.
 * **/
public class TypeCheckVisitor extends AnalysisVisitor {

    private String currentMethod;

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::getMethodName);
        addVisit(Kind.NEGATION, this::checkNegation);
        addVisit(Kind.BINARY_EXPR, this::checkBinaryExpression);
        addVisit(Kind.ASSIGN_STMT, this::checkAssignment);
        addVisit(Kind.ARRAY_ASSIGN, this::checkArrayAssignment);
        addVisit(Kind.ARRAY_ACCESS, this::checkArrayExpression);
    }

    private Void getMethodName(JmmNode method, SymbolTable symbolTable) {
        currentMethod = method.get("funcName");
        return null;
    }

    private Void checkNegation(JmmNode negExprNode, SymbolTable symbolTable) {
        Type type = getExpressionType(negExprNode.getChild(0),currentMethod, symbolTable);
        if (!Objects.equals(type.getName(), "boolean")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    negExprNode,
                    "Can't negate a non-boolean value: " + type
            ));
        }
        return null;
    }

    private Void checkBinaryExpression(JmmNode exprNode, SymbolTable symbolTable) {
        String op = exprNode.get("op");
        Type left = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable);
        Type right = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable);

        if (left == null || right == null) {
            return null;
        }

        String leftType = left.getName();
        String rightType = right.getName();
        if (!(Objects.equals(leftType, rightType) && !Objects.equals(leftType, null))) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Type mismatch between " + leftType + " and " + rightType + "."
            ));
        }

        if (List.of("+", "-", "*", "/", "<", ">").contains(op)) {
            boolean errorInt = Objects.equals(leftType, "int") && !Objects.equals(rightType, "int") || Objects.equals(rightType, "int") && !Objects.equals(leftType, "int");
            boolean errorString = Objects.equals(leftType, "String") && !Objects.equals(rightType, "String") || Objects.equals(rightType, "String") && !Objects.equals(leftType, "String");
            if (errorInt || errorString) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        exprNode,
                        "Invalid operands for '" + op + "': " + leftType + " and " + rightType + ". Expected both to be 'int' or 'String'."
                ));
            }
        } else if (List.of("&&", "||").contains(op)) {
            if (!Objects.equals(leftType, "boolean") || !Objects.equals(rightType, "boolean")) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        exprNode,
                        "Invalid operands for '" + op + "': " + leftType + " and " + rightType + ". Expected both to be 'boolean'."
                ));
            }
        }
        return null;
    }

    private Void checkAssignment(JmmNode assignStmtNode, SymbolTable symbolTable) {
        String variable = assignStmtNode.get("variable");
        JmmNode expression = assignStmtNode.getChild(0);

        // Get left hand side type
        String variableType = getVariableType(variable, currentMethod, symbolTable).getName();
        if (variableType == null) {  // in case it wasn't initialized
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignStmtNode,
                    "Variable '" + variable + "' not initialized in '" + currentMethod + "'."
            ));
        }
        // Get right hand side type
        String exprType = getExpressionType(expression, currentMethod, symbolTable).getName();

        // Both sides must be of the same type
        if (!Objects.equals(variableType, exprType)) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    assignStmtNode,
                    "Assignment of '" + variable + "' is not of type '" + exprType + "'"
            ));
        }
        return null;
    }

    private Void checkArrayAssignment(JmmNode assignStmtNode, SymbolTable symbolTable) {
        String arrayName = assignStmtNode.get("array");
        String indexType = getExpressionType(assignStmtNode.getChild(0), currentMethod, symbolTable).getName();
        String valueType = getExpressionType(assignStmtNode.getChild(1), currentMethod, symbolTable).getName();

        // array must have been initialized first
        Type arrayType = getVariableType(arrayName, currentMethod, symbolTable);
        if (arrayType == null) {  // in case it wasn't initialized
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
    }

    private Void checkArrayExpression(JmmNode exprNode, SymbolTable symbolTable) {
        Type arrayType = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable);
        Type indexType = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable);

        // check whether it is of int array type
        if (arrayType == null || !Objects.equals(arrayType.getName(), "int") || !arrayType.isArray()) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Tried to index a non-array variable: " + arrayType.getName()
            ));
        }
        if (indexType == null || !Objects.equals(indexType.getName(), "int")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Index of array must be an integer: " + indexType.getName()
            ));
        }

        return null;
    }
}
