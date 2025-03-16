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


    private final JmmSymbolTable table;

    public TypeUtils(SymbolTable table) {
        this.table = (JmmSymbolTable) table;
    }

    public static Type newIntType() {
        return new Type("int", false);
    }

    public static Type getType(JmmNode typeNode) {
        String type = typeNode.get("baseType");
        boolean isArray = typeNode.getBoolean("isArray", false);
        boolean isVarArgs = typeNode.getBoolean("isVarArgs", false);

        if (isVarArgs) {
            return new Type(type, false);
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
     * Gets the {@link Type} of an arbitrary expression. For later use.
     *
     */
    public Type getExprType(JmmNode expr) {

        // TODO: Update when there are new types
        return new Type("int", false);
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
    public static Type getExpressionType(JmmNode exprNode, String currentMethod, SymbolTable symbolTable) {
        switch (exprNode.getKind()) {
            case "BinaryExpr": // just recurse further down
                Type leftType = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable);
                Type rightType = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable);
                if (areDifferentTypes(leftType, rightType)) {
                    return new Type("wrong", false);
                }
            case "ArrayInitializer":
                return new Type("int", true); //Recognizes arrays
            case "NewIntArray":
                Type sizeType = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable);

                //Ensure the size is an integer
                if (!Objects.equals(sizeType.getName(), "int") || sizeType.isArray()) {
                    return new Type("wrong", false);
                }

                return new Type("int", true); //Correctly recognizes new int[]
            case "MethodCall":
                String methodName = exprNode.get("method");
                Type returnType = symbolTable.getReturnType(methodName);
                List<Symbol> params = symbolTable.getParameters(methodName);

                //Handle varargs properly.
                if (params != null && !params.isEmpty()) {
                    Type lastParamType = params.get(params.size() - 1).getType();
                    if (lastParamType.isArray()) {
                        return new Type(lastParamType.getName(), true); //Return an array type for varargs.
                    }
                }

                return returnType != null ? returnType : new Type("wrong", false); //Fallback for unknown return type.

            case "IntegerLiteral":
                return new Type("int", false);
            case "Boolean":
                return new Type("boolean", false);
            case "NewObject", "VarRefExpr":
                return getVariableType(exprNode.get("name"), currentMethod, symbolTable);
            default:
                return new Type("wrong", false);
        }
        //return null;
    }

    // Retrieves variable type, which can be:
    // a parameter
    // a local field
    // class or superclass
    public static Type getVariableType(String variable, String currentMethod, SymbolTable symbolTable) {
        return symbolTable.getFields().stream()
                .filter(field -> field.getName().equals(variable))
                .map(Symbol::getType)
                .findFirst()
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
                    }
                    else if (variable.equals(superClassName)) {
                        return Optional.of(new Type(superClassName, false));
                    } else {
                        return symbolTable.getImports().stream()
                                .filter(imp -> Objects.equals(imp, variable))
                                .map(imp -> new Type(imp, false))
                                .findFirst();
                    }
                    //return Optional.empty();
                })
                .orElse(new Type("wrong", false));
    }

}
