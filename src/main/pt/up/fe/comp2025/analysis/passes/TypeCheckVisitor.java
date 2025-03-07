package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.utils.ReportUtils;

import java.lang.reflect.Parameter;
import java.util.List;
import java.util.Objects;

/**
 * Ensures valid operations.
 * **/
public class TypeCheckVisitor extends AnalysisVisitor {

    private String currentMethod;

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::getMethodName);
        addVisit(Kind.BINARY_EXPR, this::checkBinaryExpression);
        addVisit(Kind.ASSIGN_STMT, this::checkAssignment);
    }

    private Void getMethodName(JmmNode method, SymbolTable symbolTable) {
        currentMethod = method.get("funcName");
        return null;
    }

    private Void checkBinaryExpression(JmmNode node, SymbolTable symbolTable) {
        String op = node.get("op");
        String leftType = getExpressionType(node.getChild(0), symbolTable);
        String rightType = getExpressionType(node.getChild(1), symbolTable);

        if (List.of("+", "-", "*", "/").contains(op)) {
            boolean errorInt = Objects.equals(leftType, "int") && !Objects.equals(rightType, "int") || Objects.equals(rightType, "int") && !Objects.equals(leftType, "int");
            boolean errorString = Objects.equals(leftType, "String") && !Objects.equals(rightType, "String") || Objects.equals(rightType, "String") && !Objects.equals(leftType, "String");
            if (errorInt || errorString) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        node,
                        "Invalid operands for '" + op + "': " + leftType + " and " + rightType + ". Expected both to be 'int' or 'String'."
                ));
            }
        } else if (op.equals("&&")) {
            if (!Objects.equals(leftType, "boolean") || !Objects.equals(rightType, "boolean")) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        node,
                        "Invalid operands for '" + op + "': " + leftType + " and " + rightType + ". Expected both to be 'boolean'."
                ));
            }
        }
        return null;
    }

    private Void checkAssignment(JmmNode node, SymbolTable symbolTable) {
        String variable = node.get("variable");
        JmmNode expression = node.getChild(0);

        // Check whether the variable was already declared
        var variableType = symbolTable.getParameters(currentMethod).stream()
                .filter(param -> param.getName().equals(variable))
                .map(symbol -> symbol.getType().getName())
                .findFirst()
                .or(() -> symbolTable.getLocalVariables(currentMethod).stream()
                        .filter(param -> param.getName().equals(variable))
                        .map(symbol -> symbol.getType().getName())
                        .findFirst()
                ).orElse(null);
        if (variableType != null) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    node,
                    "Variable '" + variable + "' not initialized in '" + currentMethod + "'."
            ));
        }
        // Check whether the expression on the right hand side is valid
        String exprType = getExpressionType(expression, symbolTable);

        // Both sides must be of the same type
        if (!Objects.equals(variableType, exprType)) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    node,
                    "Assignment of '" + variable + "' is not of type '" + exprType + "'"
            ));
        }
        return null;
    }

    private String getExpressionType(JmmNode node, SymbolTable symbolTable) {
        switch (node.getKind()) {
            case "IntegerLiteral":
                return "int";
            case "Boolean":
                return "boolean";
            case "Negation":  // can only perform negation if expr is boolean
                String type = getExpressionType(node.getChild(0), symbolTable);
                if (Objects.equals(type, "boolean")) {
                    return "boolean";
                } else {
                    throw new RuntimeException("Can't negate non-boolean value: " + type);
                }
            case "BinaryExpr": // both operands must be of the same type
                String leftType = getExpressionType(node.getChild(0), symbolTable);
                String rightType = getExpressionType(node.getChild(1), symbolTable);
                if (Objects.equals(leftType, rightType)) {  // valid type check is done later
                    return leftType;
                } else {
                    throw new RuntimeException("Type mismatch in binary expression: " + leftType + " and " + rightType);
                }
            case "VarRefExpr": // retrieve variable type, which is either a parameter or a local field
                return symbolTable.getParameters(currentMethod).stream()
                        .filter(param -> param.getName().equals(node.get("name")))
                        .map(symbol -> symbol.getType().getName())
                        .findFirst()
                        .or(() -> symbolTable.getLocalVariables(currentMethod).stream()
                                .filter(param -> param.getName().equals(node.get("name")))
                                .map(symbol -> symbol.getType().getName())
                                .findFirst()
                        )
                        .orElse(null);
        }
        return null;
    }
}
