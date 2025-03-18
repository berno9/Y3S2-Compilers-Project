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

import static pt.up.fe.comp2025.ast.Kind.EXPR;
import static pt.up.fe.comp2025.ast.Kind.PARAM;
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
        addVisit(Kind.ARRAY_ACCESS, this::checkArrayAccessExpr);
        addVisit(Kind.METHOD_CALL, this::checkMethodCall);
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

    private Void checkArrayAccessExpr(JmmNode exprNode, SymbolTable symbolTable) {
        Type arrayType = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable); // VarRefExpr (int, true)
        Type indexType = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable); // (int, false)

        if (arrayType == null || indexType == null) {
            throw new RuntimeException("Type not handled in getExpressionType.");
        }
        // check whether it is of int array type or varArgs
        if (!(Objects.equals(arrayType.getName(), "int") && arrayType.isArray()) &&
                !Objects.equals(arrayType.getName(), "varArgs")) {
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

    private Void checkMethodCall(JmmNode callNode, SymbolTable symbolTable) {
        // check whether object is itself or is imported
        Type variableType = getExpressionType(callNode.getChild(0), currentMethod, symbolTable);
        if (!(Objects.equals(variableType.getName(), symbolTable.getClassName()) ||
                Objects.equals(variableType.getName(), "this")) &&
                !symbolTable.getImports().contains(variableType.getName())) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Tried to call a method on a non-declared object: " + variableType.getName()
            ));
        }
        // method must be of class or imported
        String method = callNode.get("method");
        boolean methodInClass = symbolTable.getMethods().contains(method);
        // method works if variable is imported
        if(symbolTable.getImports().contains(variableType.getName()) && !methodInClass) {
            return null;
        }
        boolean methodImported = symbolTable.getImports().contains(symbolTable.getSuper());
        if (!methodInClass && !methodImported) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Tried to call a method that does not exist: " + method
            ));
        }
        // Method arguments must be of the correct type and correct length (according to varArgs)
        List<JmmNode> arguments = callNode.getChildren(EXPR).subList(1, callNode.getChildren(EXPR).size());
        System.out.println("Arguments: " + arguments);
        List<Symbol> params = symbolTable.getParameters(method);
        System.out.println("Parameters: " + params);
        if (arguments.isEmpty() && params != null || params == null && !arguments.isEmpty()) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Different number of arguments: " + arguments.size()
            ));
            return null;
        }
        else if (arguments.isEmpty()) { // both don't have arguments
            return null;
        }
        boolean cond1 = Objects.equals(params.getLast().getType().getName(), "varArgs") &&
                arguments.size() < params.size();
        boolean cond2 = !Objects.equals(params.getLast().getType().getName(), "varArgs") &&
                arguments.size() != params.size();
        if (cond1 || cond2) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Not enough arguments for method: " + method
            ));
        }
        // check whether varArgs is correct
        int j = 0;
        for (JmmNode argument : arguments) { // arguments can be variables, integers, ...
            var varType = getExpressionType(argument, currentMethod, symbolTable);
            boolean condTrue1 = areDifferentTypes(varType, params.get(j).getType()) &&
                    params.get(j).getType().getName().equals("varArgs") && j == params.size() - 1 &&
                    varType.getName().equals("int");
            boolean condTrue2 = !areDifferentTypes(varType, params.get(j).getType());
            if (condTrue1) {
                continue;
            } else if (condTrue2) {
                j++;
            } else {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        callNode,
                        "Called arguments do not match expected parameters: " + method
                ));
                break;
            }
        }
        return null;
    }

    private Void checkNewArrayExpr(JmmNode newExprNode, SymbolTable symbolTable) {
        Type sizeExprType = getExpressionType(newExprNode.getChild(0), currentMethod, symbolTable);

        if (!sizeExprType.getName().equals("int")) {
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
