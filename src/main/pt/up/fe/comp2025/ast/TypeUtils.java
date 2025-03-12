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
            case "NewIntArray", "ArrayInitializer":
                return new Type("int", true);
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
        System.out.println("-1 \n");
        return symbolTable.getParameters(currentMethod).stream()
                .filter(param -> param.getName().equals(variable))
                .map(Symbol::getType)
                .findFirst()
                .or(() -> symbolTable.getLocalVariables(currentMethod).stream()
                        .filter(param -> param.getName().equals(variable))
                        .map(Symbol::getType)
                        .findFirst()
                )
                .or(() -> {
                    System.out.println("0 \n");
                    String className = symbolTable.getClassName();
                    String superClassName = symbolTable.getSuper();

                    if (variable.equals(className)) {
                        System.out.println("1 \n");
                        return Optional.of(new Type(className, false));
                    }
                    else if (variable.equals(superClassName)) {
                        System.out.println("2 \n");
                        return Optional.of(new Type(superClassName, false));
                    } else {
                        System.out.println("3 \n");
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
