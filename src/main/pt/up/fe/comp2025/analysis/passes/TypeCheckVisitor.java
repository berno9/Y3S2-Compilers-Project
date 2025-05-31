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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static pt.up.fe.comp2025.ast.Kind.EXPR;
import static pt.up.fe.comp2025.ast.Kind.PARAM;
import static pt.up.fe.comp2025.ast.TypeUtils.*;

/**
 * Ensures valid operations.
 * **/
public class TypeCheckVisitor extends AnalysisVisitor {

    private TypeUtils typeUtils;

    @Override
    public void buildVisitor() {
        addVisit(Kind.METHOD_DECL, this::getMethodName);
        addVisit(Kind.NEGATION, this::checkNegation);
        addVisit(Kind.BINARY_EXPR, this::checkBinaryExpr);
        addVisit(Kind.ARRAY_ACCESS, this::checkArrayAccessExpr);
        addVisit(Kind.METHOD_CALL, this::checkMethodCall);
        addVisit(Kind.NEW_INT_ARRAY, this::checkNewArrayExpr);
        addVisit(Kind.ARRAY_INITIALIZER, this::checkArrayInitializerExpr);
        addVisit(Kind.ARRAY_LENGTH, this::checkArrayLength);
    }

    private Void getMethodName(JmmNode method, SymbolTable symbolTable) {
        String currentMethod = method.get("funcName");
        typeUtils = new TypeUtils(currentMethod, symbolTable);
        // check  VarArgs
        boolean foundVarArgs = false;
        List<JmmNode> params = method.getChildren(PARAM);
        for (int i = 0; i < params.size(); i++) {
            JmmNode param = params.get(i);
            if (Objects.equals(getType(param.getChild(0)).getName(), "varArgs")) {
                if (foundVarArgs || i != params.size() - 1) {
                    addReport(ReportUtils.buildErrorReport(
                            Stage.SEMANTIC,
                            method,
                            "VarArgs must only be the last parameter: " + param
                    ));
                }
                foundVarArgs = true;
            }
        }
        return null;
    }

    private Void checkNegation(JmmNode negExprNode, SymbolTable symbolTable) {
        Type type = typeUtils.getExprType(negExprNode.getChild(0));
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
        Type left = typeUtils.getExprType(exprNode.getChild(0));
        Type right = typeUtils.getExprType(exprNode.getChild(1));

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
            boolean errorInt = !Objects.equals(leftName, "int") || !Objects.equals(rightName, "int");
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
        Type arrayType = typeUtils.getExprType(exprNode.getChild(0)); // VarRefExpr (int, true)
        Type indexType = typeUtils.getExprType(exprNode.getChild(1)); // (int, false)

        // check whether it is of int array type or varArgs
        if (!(Objects.equals(arrayType.getName(), "int") && arrayType.isArray()) &&
                !Objects.equals(arrayType.getName(), "varArgs")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Tried to index a non-array variable: " + arrayType.getName()
            ));
        }
        if (!(Objects.equals(indexType.getName(), "int") && !indexType.isArray())) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Index of array must be an integer: " + indexType.getName()
            ));
        }
        return null;
    }

    private Void checkMethodCall(JmmNode callNode, SymbolTable symbolTable) {
        //  Verifica se o objeto (receiver) é da própria classe ou está importado
        JmmNode variable = callNode.getChild(0);
        while (!Objects.equals(variable.getKind(), "VarRefExpr") && !variable.getChildren().isEmpty()) {
            variable = variable.getChild(0);
        }
        Type variableType = typeUtils.getExprType(variable);
        if (!Objects.equals(variableType.getName(), symbolTable.getClassName())
                && !typeUtils.inImports(variableType.getName())
                && !typeUtils.inImports(variable.get("name"))) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Tried to call a method on a non-declared object: " + variable
            ));
        }

        String method = callNode.get("method");
        boolean methodInClass = typeUtils.methodInClass(method);
        boolean extendsImport = Objects.equals(variableType.getName(), symbolTable.getClassName())
                && symbolTable.getSuper() != null
                && typeUtils.inImports(symbolTable.getSuper());
        boolean otherImportCase = typeUtils.inImports(variable.get("name"));
        if ((typeUtils.inImports(variableType.getName()) || extendsImport || otherImportCase)
                && !methodInClass) {
            return null;
        }
        boolean methodImported = typeUtils.inImports(symbolTable.getSuper());
        if (!methodInClass && !methodImported) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Tried to call a method that does not exist: " + method
            ));
        }
        List<JmmNode> arguments = callNode.getChildren(EXPR).subList(1, callNode.getChildren(EXPR).size());
        List<Symbol> params = typeUtils.methodInClass(method)
                ? symbolTable.getParameters(method)
                : new ArrayList<>();

        if (arguments.isEmpty() && !params.isEmpty()
                || params.isEmpty() && !arguments.isEmpty()) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Different number of arguments: " + arguments.size()
            ));
            return null;
        } else if (arguments.isEmpty()) {
            // nem argumentos nem parâmetros → OK
            return null;
        }
        boolean cond1 = Objects.equals(params.get(params.size() - 1).getType().getName(), "varArgs")
                && arguments.size() < params.size() - 1;
        boolean cond2 = !Objects.equals(params.get(params.size() - 1).getType().getName(), "varArgs")
                && arguments.size() != params.size();
        if (cond1 || cond2) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    callNode,
                    "Not enough arguments for method: " + method
            ));
        }
        int j = 0;
        for (JmmNode argument : arguments) {
            Type actualType = typeUtils.getExprType(argument); // ex: ("String", true) se for args[]
            Type formalType = params.get(j).getType();
            boolean isArgsVar = false;
            if (argument.getKind().equals("VarRefExpr")) {
                String varName = argument.get("name");
                if (varName.equals("args")) {
                    isArgsVar = true;
                }
            }
            if (isArgsVar
                    && Objects.equals(actualType.getName(), "String")
                    && actualType.isArray()
                    && Objects.equals(formalType.getName(), "String")
                    && !formalType.isArray()) {
                // Aceita args (String[]) para String sem reportar erro
                j++;
                continue;
            }

            boolean condTrue1 = areDifferentTypes(actualType, formalType)
                    && Objects.equals(formalType.getName(), "varArgs")
                    && j == params.size() - 1
                    && Objects.equals(actualType.getName(), "int");
            boolean condTrue2 = !areDifferentTypes(actualType, formalType);

            if (condTrue1) {
                continue;
            } else if (condTrue2) {
                // Tipo bate exatamente, passa ao próximo parâmetro
                j++;
            } else {
                // Tipo incompatível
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
        Type sizeExprType = typeUtils.getExprType(newExprNode.getChild(0));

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
                        typeUtils.getExprType(child).getName().equals("int"));
        if (!allInt) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Array elements must all be integers."
            ));
        }
        return null;
    }

    private Void checkArrayLength(JmmNode exprNode, SymbolTable symbolTable) {
        Type arrayType = typeUtils.getExprType(exprNode.getChild(0));
        String method = exprNode.get("method");
        if (!arrayType.getName().equals("int") || !arrayType.isArray() || !Objects.equals(method, "length")) {
            addReport(ReportUtils.buildErrorReport(
                    Stage.SEMANTIC,
                    exprNode,
                    "Length method called on array threw an error: " + method
            ));
        }
        return null;
    }
}
