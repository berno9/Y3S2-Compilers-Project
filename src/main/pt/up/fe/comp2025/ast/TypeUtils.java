package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Utility methods regarding types.
 */
public class TypeUtils {


    private final JmmSymbolTable symbolTable;
    private String currentMethod;

    public TypeUtils(SymbolTable table) {
        this.symbolTable = (JmmSymbolTable) table;
        //currentMethod = null;
    }

    public TypeUtils(String currentMethod, SymbolTable table) {
        this.symbolTable = (JmmSymbolTable) table;
        this.currentMethod = currentMethod;
    }

    public void setCurrentMethod(String method) {
        this.currentMethod = method;
    }

    public static Type newIntType() {
        return new Type("int", false);
    }

    public static Type getType(JmmNode typeNode) {
        String type = typeNode.get("baseType");
        boolean isArray = typeNode.getBoolean("isArray", false);
        boolean isVarArgs = typeNode.getBoolean("isVarArgs", false);

        if (isVarArgs) {
            return new Type("varArgs", false);
        }
        return new Type(type, isArray);
    }

    public static Type convertType(JmmNode typeNode) {

        String type = typeNode.get("baseType");
        boolean isArray = typeNode.getBoolean("isArray", false);
        boolean isVarArgs = typeNode.getBoolean("isVarArgs", false);

        if (isVarArgs) {
            return new Type("varArgs", false);
        }
        return new Type(type, isArray);
    }

    /**
     * Returns all but the last import from a String of chained imports.
     */
    public static String getBeforeLastImport(String str) {
        int lastDot = str.lastIndexOf(".");
        return (lastDot == -1) ? "" : str.substring(0, lastDot);
    }

    /**
     * Returns the last import from a String of chained imports.
     */
    public static String getLastImport(String str) {
        int lastDot = str.lastIndexOf(".");
        return (lastDot == -1) ? str : str.substring(lastDot + 1);
    }

    /**
     * Returns true if variable type is found in imports.
     */
    public boolean inImports(String variableType) {
        return symbolTable.getImports().stream().anyMatch(imp -> getLastImport(imp).equals(variableType));
    }

    public boolean isDeclared(JmmNode node) {
        while (!node.hasAttribute("name")) {
            node = node.getChild(0);
        }
        var name = node.get("name");
        return symbolTable.getFields().stream().anyMatch(f -> f.getName().equals(name)) ||
                symbolTable.getParameters(currentMethod).stream().anyMatch(p -> p.getName().equals(name)) ||
                symbolTable.getLocalVariables(currentMethod).stream().anyMatch(l -> l.getName().equals(name));
    }

    /**
     * Returns true if a variable is a field.
     */
    public boolean isField(String variableName) {
        return symbolTable.getFields().stream().anyMatch(f -> f.getName().equals(variableName)) &&
                symbolTable.getParameters(currentMethod).stream().noneMatch(p -> p.getName().equals(variableName)) &&
                symbolTable.getLocalVariables(currentMethod).stream().noneMatch(l -> l.getName().equals(variableName));
    }

    /**
     * Returns true if a called method exists in its class.
     */
    public boolean methodInClass(String methodName) {
        return symbolTable.getMethods().contains(methodName);
    }

    /**
     * Returns true if two types are different.
     *
     */
    public static boolean areDifferentTypes(Type type1, Type type2) {
        if (type1 == null || type2 == null) {
            return false;
        }
        return !(Objects.equals(type1.getName(), type2.getName()) && type1.isArray() == type2.isArray());
    }

    public List<Type> getExprType(JmmNode exprNode, boolean ignore) {
        if (!Objects.equals(exprNode.getKind(), "MethodCall"))
            return List.of(getExprType(exprNode), new Type("empty", false));

        String methodName = exprNode.get("method");
        if (methodInClass(methodName)) {
            return List.of(symbolTable.getReturnType(methodName), new Type("import", false));
        }
        return List.of(new Type("import", false), new Type("empty", false));
    }

    /**
     * Gets the {@link Type} of an arbitrary expression in a method.
     *
     */
    public Type getExprType(JmmNode exprNode) {
        switch (exprNode.getKind()) {
            case "BinaryExpr":
                String operator = exprNode.get("op");
                Type leftType = getExprType(exprNode.getChild(0));
                Type rightType = getExprType(exprNode.getChild(1));
                if (areDifferentTypes(leftType, rightType)) {
                    return new Type("wrong1", false);
                }
                return List.of("+", "-", "*", "/").contains(operator) ? new Type("int", false)
                        : new Type("boolean", false); // '>' and '<' require int operands but return a boolean
            case "MethodCall":
                String methodName = exprNode.get("method"); // get type of rightmost method call
                if (methodInClass(methodName)) {
                    return symbolTable.getReturnType(methodName);
                }
                return new Type("import", false); // otherwise, it's imported
            case "ParenthesizedExpr": // Recurse further down
                return getExprType(exprNode.getChild(0));
            case "NewIntArray", "ArrayInitializer":
                return new Type("int", true);
            case "IntegerLiteral", "ArrayAccess", "ArrayLength":
                return new Type("int", false);
            case "Boolean", "Negation":
                return new Type("boolean", false);
            case "NewObject", "VarRefExpr":
                return getVarType(exprNode.get("name"));
            case "ThisExpr":
                return Objects.equals(currentMethod, "main") ? new Type("wrong33", false)
                        : new Type(symbolTable.getClassName(), false);
            default:
                return new Type("wrong3", false);
        }
        //return new Type("wrong", false);
    }

    /**
     * Retrieves variable type, which can be:
     * a global field
     * a parameter
     * a local field
     * class or superclass object
     * imported
     **/
    public Type getVarType(String variable) {
        // If inside 'main', do NOT check fields
        Optional<Type> typeOpt = Objects.equals(currentMethod, "main")
                ? Optional.empty()
                : symbolTable.getFields().stream()
                .filter(field -> field.getName().equals(variable))
                .map(Symbol::getType)
                .findFirst();
        return typeOpt
                .or(() -> symbolTable.getParameters(currentMethod).stream()
                        .filter(param -> param.getName().equals(variable))
                        .map(Symbol::getType)
                        .findFirst()
                )
                .or(() -> symbolTable.getLocalVariables(currentMethod).stream()
                        .filter(param -> param.getName().equals(variable))
                        .map(Symbol::getType)
                        .findFirst()
                )
                .or(() -> {
                    String className = symbolTable.getClassName();
                    String superClassName = symbolTable.getSuper();

                    if (variable.equals(className)) {
                        return Optional.of(new Type(className, false));
                    } else if (variable.equals(superClassName)) {
                        return Optional.of(new Type(superClassName, false));
                    } else {
                        return symbolTable.getImports().stream()
                                .filter(imp -> Objects.equals(imp, variable))
                                .map(imp -> new Type(imp, false))
                                .findFirst();
                    }
                })
                .orElse(new Type("wrong4", false));
    }

}
