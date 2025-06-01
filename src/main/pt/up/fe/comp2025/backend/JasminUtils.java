package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.AssignInstruction;
import org.specs.comp.ollir.inst.BinaryOpInstruction;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2025.optimization.OptUtils;
import pt.up.fe.specs.util.exceptions.NotImplementedException;

import java.util.Optional;


public class JasminUtils {

    private final OllirResult ollirResult;
    private static final String NL = "\n";

    public JasminUtils(OllirResult ollirResult) {
        // Can be useful to have if you expand this class with more methods
        this.ollirResult = ollirResult;
    }

    public String toJasminType(Type type, boolean specialCase) {
        if (specialCase && (type instanceof ClassType classType))
            return "L" + classType.getName() + ";";
        return toJasminType(type);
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

    public String checkIincOptimization(AssignInstruction assign, Descriptor reg, Operand operand) {

        StringBuilder code = new StringBuilder();
        // variable = variable + constant
        if (assign.getRhs() instanceof BinaryOpInstruction binaryOp &&
                binaryOp.getOperation().getOpType() == OperationType.ADD &&
                binaryOp.getLeftOperand() instanceof Operand leftOp &&
                leftOp.getName().equals(operand.getName()) &&
                binaryOp.getRightOperand() instanceof LiteralElement literal) {

            // Use iinc optimization
            int incrementValue = Integer.parseInt(literal.getLiteral());
            //limits.updateLocals(reg.getVirtualReg());
            code.append("iinc ").append(reg.getVirtualReg()).append(" ").append(incrementValue).append(NL);
            return code.toString();
        }

        // variable = constant + variable
        if (assign.getRhs() instanceof BinaryOpInstruction binaryOp &&
                binaryOp.getOperation().getOpType() == OperationType.ADD &&
                binaryOp.getRightOperand() instanceof Operand rightOp &&
                rightOp.getName().equals(operand.getName()) &&
                binaryOp.getLeftOperand() instanceof LiteralElement literal) {

            // Use iinc optimization
            int incrementValue = Integer.parseInt(literal.getLiteral());
            //limits.updateLocals(reg.getVirtualReg());
            code.append("iinc ").append(reg.getVirtualReg()).append(" ").append(incrementValue).append(NL);
            return code.toString();
        }
        return "";
    }

    public String getModifier(AccessModifier accessModifier) {
        return accessModifier != AccessModifier.DEFAULT ?
                accessModifier.name().toLowerCase() + " " :
                "";
    }

    public boolean isZeroLiteral(Element operand) {
        return operand instanceof LiteralElement literal &&
                "0".equals(literal.getLiteral());
    }

    public String getFullImport(String lastImport) {
        var allImports = ollirResult.getOllirClass().getImports(); // complete imports separated by "."
        Optional<String> imp = allImports.stream().filter(i -> i.endsWith(lastImport)).findFirst();
        if (imp.isEmpty()) {
            return lastImport;
        }
        String fullImport = imp.get();
        return String.join("/", fullImport.split("\\."));
    }
}
