package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.specs.util.exceptions.NotImplementedException;


public class JasminUtils {

    private final OllirResult ollirResult;

    public JasminUtils(OllirResult ollirResult) {
        // Can be useful to have if you expand this class with more methods
        this.ollirResult = ollirResult;
    }

    public String toJasminType(Type type) {
        if (type instanceof ArrayType) {
            if (((BuiltinType) ((ArrayType) type).getElementType()).getKind() == BuiltinKind.STRING) {
                return  "[Ljava/lang/String;";
            }
            return "[I";
        }
        if (type instanceof ClassType classType) {
            return classType.getName();
        }
        var elementType = ((BuiltinType) type).getKind();
        return switch (elementType) {
            case INT32 -> "I";
            case BOOLEAN -> "Z";
            case VOID -> "V";
            default -> "wrong";
        };
    }

    public String toJasminInst(Type type) {
        if (type instanceof ArrayType || type instanceof ClassType) {
            return "a";
        }
        var elementType = ((BuiltinType) type).getKind();
        return switch (elementType) {
            case INT32, BOOLEAN -> "i";
            case VOID -> "";
            default -> throw new NotImplementedException(elementType);
        };
    }

    public String getModifier(AccessModifier accessModifier) {
        return accessModifier != AccessModifier.DEFAULT ?
                accessModifier.name().toLowerCase() + " " :
                "";
    }
}
