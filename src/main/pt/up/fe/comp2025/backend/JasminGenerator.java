package pt.up.fe.comp2025.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;
import org.specs.comp.ollir.tree.TreeNode;
import org.specs.comp.ollir.type.ArrayType;
import org.specs.comp.ollir.type.ClassType;
import org.specs.comp.ollir.type.Type;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.specs.util.classmap.FunctionClassMap;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import pt.up.fe.specs.util.utilities.StringLines;

import java.util.*;
import java.util.stream.Collectors;


/**
 * Generates Jasmin code from an OllirResult.
 * <p>
 * One JasminGenerator instance per OllirResult.
 */
public class JasminGenerator {

    private static final String NL = "\n";
    private static final String TAB = "   ";

    private final OllirResult ollirResult;

    List<Report> reports;

    String code;

    Method currentMethod;

    Limits limits;

    private final JasminUtils types;

    private final FunctionClassMap<TreeNode, String> generators;

    int labelIndex = 0;

    public JasminGenerator(OllirResult ollirResult) {
        this.ollirResult = ollirResult;

        reports = new ArrayList<>();
        code = null;
        currentMethod = null;

        types = new JasminUtils(ollirResult);

        this.generators = new FunctionClassMap<>();
        generators.put(ClassUnit.class, this::generateClassUnit);
        generators.put(Method.class, this::generateMethod);
        generators.put(PutFieldInstruction.class, this::generatePutField);
        generators.put(GetFieldInstruction.class, this::generateGetField);
        generators.put(AssignInstruction.class, this::generateAssign);
        generators.put(SingleOpInstruction.class, this::generateSingleOp);
        generators.put(LiteralElement.class, this::generateLiteral);
        generators.put(Operand.class, this::generateOperand);
        generators.put(BinaryOpInstruction.class, this::generateBinaryOp);
        generators.put(UnaryOpInstruction.class, this::generateUnaryOp);
        generators.put(NewInstruction.class, this::generateNew);
        generators.put(ArrayLengthInstruction.class, this::generateArrayLength);
        generators.put(InvokeSpecialInstruction.class, this::generateInvokeSpecial);
        generators.put(SingleOpCondInstruction.class, this::generateSingleOpCond);
        generators.put(OpCondInstruction.class, this::generateOpCond);
        generators.put(GotoInstruction.class, this::generateGoto);
        generators.put(InvokeStaticInstruction.class, this::generateInvokeStatic);
        generators.put(InvokeVirtualInstruction.class, this::generateInvokeVirtual);
        generators.put(ReturnInstruction.class, this::generateReturn);
    }

    private String apply(TreeNode node) {
        var code = new StringBuilder();

        // Print the corresponding OLLIR code as a comment
        //code.append("; ").append(node).append(NL);

        code.append(generators.apply(node));

        return code.toString();
    }


    public List<Report> getReports() {
        return reports;
    }

    public String build() {

        // This way, build is idempotent
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }

        return code;
    }


    private String generateClassUnit(ClassUnit classUnit) {

        var code = new StringBuilder();

        // generate class name
        var className = ollirResult.getOllirClass().getClassName();
        code.append(".class ").append(className).append(NL).append(NL);

        // doing: When you support 'extends', this must be updated
        var fullSuperClass = ollirResult.getOllirClass().getSuperClass() != null
                                    ? ollirResult.getOllirClass().getSuperClass()
                                    : "java/lang/Object";

        code.append(".super ").append(fullSuperClass).append(NL);

        var fields = ollirResult.getOllirClass().getFields();
        fields.forEach(field -> code.append(".field public").append(TAB).append("'")
                .append(field.getFieldName()).append("' ").append(types.toJasminType(field.getFieldType()))
                .append(NL));

        // generate a single constructor method
        var defaultConstructor = """
                ;default constructor
                .method public <init>()V
                    aload_0
                    invokespecial %s/<init>()V
                    return
                .end method
                """.formatted(fullSuperClass);
        code.append(defaultConstructor);

        // generate code for all other methods
        for (var method : ollirResult.getOllirClass().getMethods()) {

            // Ignore constructor, since there is always one constructor
            // that receives no arguments, and has been already added
            // previously
            if (method.isConstructMethod()) {
                continue;
            }

            code.append(apply(method));
        }

        return code.toString();
    }


    private String generateMethod(Method method) {
        //for (var inst : method.getInstructions()) {
        //    inst.show();
        //}
        //System.out.println("Registers: " + method.getVarTable());
        //System.out.println("STARTING METHOD " + method.getMethodName());
        // set method
        currentMethod = method;
        limits = new Limits();

        // update locals with number of parameters
        limits.updateLocals((method.isStaticMethod() ? 0 : 1) + method.getParams().size());

        var code = new StringBuilder();

        // calculate modifier
        var modifier = types.getModifier(method.getMethodAccessModifier());
        modifier += method.isStaticMethod() ? "static " : "";

        var methodName = method.getMethodName();

        // doing: Hardcoded param types and return type, needs to be expanded
        String params = method.getParams().stream()
                .map(param -> types.toJasminType(param.getType(), true))
                .collect(Collectors.joining());
        var returnType = types.toJasminType(method.getReturnType(), true);

        code.append("\n.method ").append(modifier)
                .append(methodName).append("(").append(params).append(")")
                .append(returnType).append(NL);

        // handle labels
        StringBuilder code_temp = new StringBuilder();
        Map<Instruction, String> instructionLabels = new HashMap<>();
        for (Map.Entry<String, Instruction> entry : method.getLabels().entrySet()) {
            instructionLabels.put(entry.getValue(), entry.getKey());
        }
        for (var inst : method.getInstructions()) {
            if (instructionLabels.containsKey(inst)) {
                code_temp.append(instructionLabels.get(inst)).append(":").append(NL);
            }
            var instCode = StringLines.getLines(apply(inst)).stream()
                    .collect(Collectors.joining(NL + TAB, TAB, NL));

            code_temp.append(instCode);
        }
        // Add limits
        code.append(TAB).append(".limit stack ").append(limits.getMaxStack()).append(NL);
        code.append(TAB).append(".limit locals ").append(limits.getMaxLocals()).append(NL);

        code.append(code_temp).append(".end method\n");

        // unset method
        currentMethod = null;
        limits = null;
        labelIndex = 0;
        //System.out.println("ENDING METHOD " + method.getMethodName());
        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {
        var code = new StringBuilder();

        // store value in the stack in destination
        var lhs = assign.getDest();
        var operand = (Operand) lhs;
        // get register
        var reg = currentMethod.getVarTable().get(operand.getName());
        String underScore = reg.getVirtualReg() > 3 ? " " : "_";

        if (lhs instanceof ArrayOperand) {
            //code.append(apply(lhs));
            code.append("aload").append(underScore).append(reg.getVirtualReg()).append(NL);
            code.append(apply(((ArrayOperand) lhs).getIndexOperands().getFirst()));
            code.append(apply(assign.getRhs()));
            code.append("iastore").append(NL);
            limits.increment();
            limits.decrement(3);
            limits.updateLocals(reg.getVirtualReg());
            return code.toString();
        }

        String iincInst = types.checkIincOptimization(assign, reg, operand);
        if (!Objects.equals(iincInst, "")) {
            code.append(iincInst);
            limits.updateLocals(reg.getVirtualReg());
            return code.toString();
        }

        // generate code for loading what's on the right
        code.append(apply(assign.getRhs()));

        if (!(lhs instanceof Operand)) {
            throw new NotImplementedException(lhs.getClass());
        }

        // doing: Hardcoded for int type, needs to be expanded
        limits.updateLocals(reg.getVirtualReg());
        limits.decrement();
        code.append(types.toJasminInst(operand.getType())).append("store").append(underScore).append(reg.getVirtualReg()).append(NL);

        return code.toString();
    }

    private String generatePutField(PutFieldInstruction fieldInstr) {
        StringBuilder code = new StringBuilder();
        List<Element> operands = fieldInstr.getOperands();

        // Load object reference
        var objectRef = operands.getFirst();
        code.append(apply(objectRef));

        // Load value to store
        var value = operands.getLast();
        code.append(apply(value));

        // Get field name and type
        var fieldName = ((Operand) operands.get(1)).getName();
        var fieldType = operands.get(1).getType();
        var jasminFieldType = types.toJasminType(fieldType);

        var className = ollirResult.getOllirClass().getClassName();

        code.append("putfield ")
                .append(className).append("/")
                .append(fieldName).append(" ")
                .append(jasminFieldType)
                .append(NL);
        limits.decrement(2);
        return code.toString();
    }

    private String generateGetField(GetFieldInstruction getFieldInstruction) {
        StringBuilder code = new StringBuilder();
        List<Element> operands = getFieldInstruction.getOperands();

        code.append(apply(operands.getFirst()));
        //code.append(apply(operands.getLast()));
        String fieldName = ((Operand) operands.get(1)).getName();
        Type fieldType = operands.get(1).getType();
        var jasminFieldType = types.toJasminType(fieldType);
        var className = ollirResult.getOllirClass().getClassName();

        code.append("getfield ")
                .append(className).append("/")
                .append(fieldName).append(" ")
                .append(jasminFieldType)
                .append(NL);
        limits.decrement();
        limits.increment();
        return code.toString();
    }

    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        limits.increment();
        int value = Integer.parseInt(literal.getLiteral());

        if (value >= -1 && value <= 5) {
            return "iconst_" + value + NL;
        } else if (value >= -128 && value <= 127) {
            return "bipush " + value + NL;
        } else if (value >= -32768 && value <= 32767) {
            return "sipush " + value + NL;
        } else {
            return "ldc " + value + NL;
        }
    }

    private String generateOperand(Operand operand) {
        if (operand.getName().equals(ollirResult.getOllirClass().getClassName()) ||
                !currentMethod.getVarTable().containsKey(operand.getName())) {
            return "";
        }
        // get register
        var reg = currentMethod.getVarTable().get(operand.getName());
        String underScore = reg.getVirtualReg() > 3 ? " " : "_";

        if (operand instanceof ArrayOperand) {
            StringBuilder code = new StringBuilder();
            code.append("aload").append(underScore).append(reg.getVirtualReg()).append(NL);
            code.append(apply(((ArrayOperand) operand).getIndexOperands().getFirst()));
            code.append("iaload").append(NL);
            limits.increment();
            limits.decrement(2);
            limits.increment();
            return code.toString();
        }

        // doing: Hardcoded for int type, needs to be expanded
        limits.updateLocals(reg.getVirtualReg());
        limits.increment();
        return types.toJasminInst(operand.getType())
                + "load" + underScore + reg.getVirtualReg() + NL;
    }

    private String generateBinaryOp(BinaryOpInstruction binaryOp) {
        var code = new StringBuilder();

        // load values on the left and on the right
        if (!types.isZeroLiteral(binaryOp.getLeftOperand())) {
            code.append(apply(binaryOp.getLeftOperand()));
        }
        if (!types.isZeroLiteral(binaryOp.getRightOperand())) {
            code.append(apply(binaryOp.getRightOperand()));
        }

        String trueLabel = "j_true_" + labelIndex;
        String endLabel = "j_end" + labelIndex;
        labelIndex++;

        // doing: Hardcoded for int type, needs to be expanded
        var typePrefix = "i";

        // apply operation
        var op = switch (binaryOp.getOperation().getOpType()) {
            case LTH -> {
                // Check if we can optimize with iflt (comparison against zero)
                if (types.isZeroLiteral(binaryOp.getRightOperand())) {
                    yield "iflt " + trueLabel + NL
                            + "iconst_0" + NL
                            + "goto " + endLabel + NL
                            + trueLabel + ":" + NL
                            + "iconst_1" + NL
                            + endLabel + ":";
                } else if (types.isZeroLiteral(binaryOp.getLeftOperand())) {
                    yield "ifgt " + trueLabel + NL
                            + "iconst_0" + NL
                            + "goto " + endLabel + NL
                            + trueLabel + ":" + NL
                            + "iconst_1" + NL
                            + endLabel + ":";
                } else {
                    yield "if_icmplt " + trueLabel + NL
                            + "iconst_0" + NL
                            + "goto " + endLabel + NL
                            + trueLabel + ":" + NL
                            + "iconst_1" + NL
                            + endLabel + ":";
                }
            }
            case ADD -> typePrefix + "add";
            case SUB -> typePrefix + "sub";
            case MUL -> typePrefix + "mul";
            case DIV -> typePrefix + "div";
            default -> throw new NotImplementedException(binaryOp.getOperation().getOpType());
        };
        code.append(op).append(NL);
        // handle stack changes
        switch (binaryOp.getOperation().getOpType()) {
            case ADD, SUB, MUL, DIV -> limits.decrement();
            case LTH -> {
                limits.decrement(2);
                limits.increment();
            }
        }

        return code.toString();
    }

    private String generateUnaryOp(UnaryOpInstruction unaryOp) {
        StringBuilder code = new StringBuilder();

        code.append(apply(unaryOp.getOperand()));

        switch (unaryOp.getOperation().getOpType()) {
            case NOTB -> {
                code.append("iconst_1").append(NL);
                code.append("ixor").append(NL);
                limits.increment();
                limits.decrement(); // ixor consumes two, produces one (net -1)
            }
            default -> throw new NotImplementedException(unaryOp.getOperation().getOpType());
        }

        return code.toString();
    }

    private String generateNew(NewInstruction newInstruction) {
        StringBuilder code = new StringBuilder();
        Type callerType = newInstruction.getCaller().getType();

        if (callerType instanceof ArrayType arrayType) {
            code.append(apply(newInstruction.getArguments().getFirst()));
            String typeCode = "int";//types.toJasminType(arrayType.getElementType());
            code.append("newarray ").append(typeCode).append(NL);
            limits.decrement();
            limits.increment();
            return code.toString();
        } else if (callerType instanceof ClassType classType) {
            code.append(TAB).append("new ").append(classType.getName()).append(NL);
            //limits.increment();
            return code.toString();
        }
        throw new NotImplementedException(newInstruction.getCaller().getType());
    }

    private String generateArrayLength(ArrayLengthInstruction arrayLengthInstruction) {
        StringBuilder code = new StringBuilder();
        code.append(apply(arrayLengthInstruction.getCaller()));
        code.append("arraylength").append(NL);
        return code.toString();
    }

    private String generateInvokeSpecial(InvokeSpecialInstruction invokeSpecialInstruction) {
        StringBuilder code = new StringBuilder();
        var operands = invokeSpecialInstruction.getOperands();
        var caller = invokeSpecialInstruction.getCaller();
        String callerType = types.toJasminType(caller.getType());
        code.append(apply(invokeSpecialInstruction.getCaller()));
        code.append(NL).append("invokenonvirtual ").append(callerType)
                .append("/").append(((LiteralElement) operands.getLast()).getLiteral())
                .append("()V").append(NL);
        //limits.decrement();
        return code.toString();
    }

    private String generateSingleOpCond(SingleOpCondInstruction singleOpCondInstruction) {
        StringBuilder code = new StringBuilder();
        code.append(apply(singleOpCondInstruction.getCondition()));
        code.append("ifne ").append(singleOpCondInstruction.getLabel()).append(NL);
        limits.decrement();
        return code.toString();
    }

    private String generateOpCond(OpCondInstruction instruction) {
        StringBuilder jasmin = new StringBuilder();

        Operation operation = instruction.getCondition().getOperation();
        List<Element> operands = instruction.getOperands();

        jasmin.append(apply(operands.get(0)));
        jasmin.append(apply(operands.get(1)));

        String trueLabel = "j_true_" + labelIndex;
        String endLabel = "j_end" + labelIndex;
        labelIndex++;

        String cmpInstr = switch (operation.getOpType()) {
            case LTH -> "if_icmplt";
            case GTH -> "if_icmpgt";
            case EQ  -> "if_icmpeq";
            case NEQ -> "if_icmpne";
            case LTE -> "if_icmple";
            case GTE -> "if_icmpge";
            default -> throw new NotImplementedException("Unsupported comparison: " + operation.getOpType());
        };

        jasmin.append(cmpInstr).append(" ").append(trueLabel).append("\n");
        jasmin.append("iconst_0\n");
        jasmin.append("goto ").append(endLabel).append("\n");
        jasmin.append(trueLabel).append(":\n");
        jasmin.append("iconst_1\n");
        jasmin.append(endLabel).append(":\n");
        jasmin.append("ifne ").append(instruction.getLabel()).append(NL);

        limits.decrement(2);
        limits.increment(2);
        limits.decrement();
        return jasmin.toString();
    }


    private String generateGoto(GotoInstruction gotoInstruction) {
        return "goto " + gotoInstruction.getLabel() + NL;
    }

    private String generateInvokeStatic(InvokeStaticInstruction invokeStaticInstruction) {
        StringBuilder code = new StringBuilder();
        //code.append(apply(invokeStaticInstruction.getOperands().getLast()));
        invokeStaticInstruction.getArguments().forEach(argument -> code.append(apply(argument)));
        code.append(NL);
        String fullImport = types.getFullImport(((Operand) invokeStaticInstruction.getCaller()).getName());
        code.append("invokestatic ").append(fullImport).append("/")
                .append(((LiteralElement) invokeStaticInstruction.getOperands().get(1)).getLiteral());
        String params = invokeStaticInstruction.getArguments().stream()
                .map(param -> types.toJasminType(param.getType()))
                .collect(Collectors.joining());
        code.append("(").append(params).append(")")
                .append(Objects.equals(types.toJasminType(invokeStaticInstruction.getReturnType()), "Z") ? "V" :
                        types.toJasminType(invokeStaticInstruction.getReturnType()))
                .append(NL);
        limits.decrement(invokeStaticInstruction.getArguments().size());
        //if (invokeStaticInstruction.isIsolated()) {
            //limits.increment();
            //code.append("pop").append(NL);
        //}
        return code.toString();
    }

    private String generateInvokeVirtual(InvokeVirtualInstruction invokeVirtualInstruction) {
        StringBuilder code = new StringBuilder();
        code.append(apply(invokeVirtualInstruction.getCaller()));
        invokeVirtualInstruction.getArguments().forEach(argument -> code.append(apply(argument)));
        code.append(NL);
        code.append("invokevirtual ").append(types.toJasminType(invokeVirtualInstruction.getCaller().getType())).append("/")
                .append(((LiteralElement) invokeVirtualInstruction.getOperands().get(1)).getLiteral());
        String params = invokeVirtualInstruction.getArguments().stream()
                .map(param -> types.toJasminType(param.getType(), true))
                .collect(Collectors.joining());
        code.append("(").append(params).append(")")
                .append(types.toJasminType(invokeVirtualInstruction.getReturnType())).append(NL);
        limits.decrement(invokeVirtualInstruction.getArguments().size());
        if (invokeVirtualInstruction.isIsolated() && ollirResult.getOllirClass().getMethods()
                .stream().anyMatch(method -> method.getMethodName()
                        .equals(((LiteralElement) invokeVirtualInstruction.getMethodName()).getLiteral()))) {
            //limits.increment();
            code.append("pop").append(NL);
        }
        return code.toString();
    }

    private String generateReturn(ReturnInstruction returnInst) {
        var code = new StringBuilder();

        if (returnInst.getOperand().isPresent()) {
            code.append(apply(returnInst.getOperand().get()));
        }
        // doing: Hardcoded for int type, needs to be expanded
        String returnType = types.toJasminInst(returnInst.getReturnType());
        code.append(returnType).append("return").append(NL);
        limits.decrement();
        return code.toString();
    }
}