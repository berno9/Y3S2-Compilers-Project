package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.Objects;
import java.util.Optional;

/**
 * Utility methods regarding types.
 */
public class TypeUtils {


    private final JmmSymbolTable symbolTable;
    private final String currentMethod;

    public TypeUtils(SymbolTable table) {
        this.symbolTable = (JmmSymbolTable) table;
        currentMethod = null;
    }

    public TypeUtils(String currentMethod, SymbolTable table) {
        this.symbolTable = (JmmSymbolTable) table;
        this.currentMethod = currentMethod;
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

        // TODO: When you support new types, this must be updated
        var name = typeNode.get("baseType");
        var isArray = false;

        return new Type(name, isArray);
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

    /**
     * Gets the {@link Type} of an arbitrary expression in a method.
     *
     */
    public Type getExprType(JmmNode exprNode) {
        switch (exprNode.getKind()) {
            case "BinaryExpr": // just recurse further down
                Type leftType = getExprType(exprNode.getChild(0));
                Type rightType = getExprType(exprNode.getChild(1));
                if (areDifferentTypes(leftType, rightType)) {
                    return new Type("wrong", false);
                }
                return leftType;
            case "MethodCall":
                Type methodType = symbolTable.getReturnType(exprNode.get("method"));
                return Objects.requireNonNullElseGet(methodType, () -> new Type("wrong", false));
            case "ParenthesizedExpr": //Just recurse down
                return getExprType(exprNode.getChild(0));
            case "NewIntArray", "ArrayInitializer":
                return new Type("int", true);
            case "IntegerLiteral", "ArrayAccess", "ArrayLength":
                return new Type("int", false);
            case "Boolean":
                return new Type("boolean", false);
            case "NewObject", "VarRefExpr":
                return getVarType(exprNode.get("name"));
            case "ThisExpr":
                return new Type("this", false);
            default:
                return new Type("wrong", false);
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
                .orElse(new Type("wrong", false));
    }

}
