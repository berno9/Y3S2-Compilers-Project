package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import java.util.HashMap;
import java.util.Map;

import static org.specs.comp.ollir.OperandType.INT32;

public class JasminUtils {

    private final OllirResult ollirResult;

    public JasminUtils(OllirResult ollirResult) {
        // Can be useful to have if you expand this class with more methods
        this.ollirResult = ollirResult;
    }


    public String getModifier(AccessModifier accessModifier) {
        return accessModifier != AccessModifier.DEFAULT ?
                accessModifier.name().toLowerCase() + " " :
                "";
    }

    public String getArrayType(Type type) {
        if (type instanceof BuiltinType builtinType) {
            return switch (builtinType.getKind()) {
                case INT32 -> "int";
                case BOOLEAN -> "boolean";
                default -> throw new NotImplementedException();
            };
        }
        return "";
    }

    public String getPrefix(Type type) {
        if(type instanceof ArrayType arrayType){
            return "a";
        }
        if (type instanceof BuiltinType builtinType) {
            return switch (builtinType.getKind()) {
                case INT32 -> "i";
                case BOOLEAN -> "i";
                case STRING -> "a";
                case VOID -> "return";
                default -> throw new NotImplementedException();
            };
        }
        return "a";
    }

    public String getDescriptor(Type type) {
        if(type instanceof ArrayType arrayType){
            return "[" + getDescriptor(arrayType.getElementType());
        }
        if (type instanceof BuiltinType builtinType) {
            return switch (builtinType.getKind()) {
                case INT32 -> "I";
                case BOOLEAN -> "Z";
                case STRING -> "Ljava/lang/String;";
                case VOID -> "V";
                default -> throw new NotImplementedException();
            };
        }
        return "";
    }
}


