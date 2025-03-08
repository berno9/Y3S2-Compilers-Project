package pt.up.fe.comp2025.ast;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.symboltable.JmmSymbolTable;

import java.util.Objects;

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
     * Gets the {@link Type} of an arbitrary expression in a method.
     *
     */
    public static Type getExpressionType(JmmNode exprNode, String currentMethod, SymbolTable symbolTable) {
        switch (exprNode.getKind()) {
            case "BinaryExpr": // just recurse further down
                Type leftType = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable);
                Type rightType = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable);
            case "ArrayAccess": // same thing
                Type arrayType = getExpressionType(exprNode.getChild(0), currentMethod, symbolTable);
                Type indexType = getExpressionType(exprNode.getChild(1), currentMethod, symbolTable);
            case "IntegerLiteral":
                return new Type("int", false);
            case "Boolean":
                return new Type("boolean", false);
            case "VarRefExpr":
                return getVariableType(exprNode.get("name"), currentMethod, symbolTable);
        }
        return new Type("void", false);
    }

    // Retrieves variable type, which is either a parameter or a local field
    public static Type getVariableType(String variable, String currentMethod, SymbolTable symbolTable) {
        return symbolTable.getParameters(currentMethod).stream()
                .filter(param -> param.getName().equals(variable))
                .map(Symbol::getType)
                .findFirst()
                .or(() -> symbolTable.getLocalVariables(currentMethod).stream()
                        .filter(param -> param.getName().equals(variable))
                        .map(Symbol::getType)
                        .findFirst()
                )
                .orElse(null);
    }

}
