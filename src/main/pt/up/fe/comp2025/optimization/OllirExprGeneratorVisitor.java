package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static pt.up.fe.comp2025.ast.Kind.*;
import static pt.up.fe.comp2025.ast.TypeUtils.getType;

/**
 * Generates OLLIR code from JmmNodes that are expressions.
 */
public class OllirExprGeneratorVisitor extends AJmmVisitor<Void, OllirExprResult> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";

    private final SymbolTable table;
    private String currentMethod;

    private final TypeUtils types;
    private final OptUtils ollirTypes;


    public OllirExprGeneratorVisitor(SymbolTable table, OptUtils ollirTypes) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = ollirTypes;
    }

    public void setCurrentMethod(String method) {
        this.currentMethod = method;
    }

    @Override
    protected void buildVisitor() {
        addVisit(PARENTHESIZED_EXPR, this::visitParenthesizedExpr);
        addVisit(THIS_EXPR, this::visitThisExpr);
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        addVisit(NEGATION, this::visitNegation);
        addVisit(BINARY_EXPR, this::visitBinExpr);
        addVisit(INTEGER_LITERAL, this::visitRaw);
        addVisit(BOOLEAN, this::visitRaw);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit(NEW_INT_ARRAY, this::visitNewIntArray);
        addVisit(ARRAY_LENGTH, this::visitArrayLength);
        addVisit(ARRAY_ACCESS, this::visitArrayAccess);
        addVisit(ARRAY_INITIALIZER, this::visitArrayInitializer);
        addVisit(NEW_OBJECT, this::visitNewObject);
//        setDefaultVisit(this::defaultVisit);
    }

    private OllirExprResult visitParenthesizedExpr(JmmNode node, Void unused) {
        return visit(node.getChild(0));
    }

    private OllirExprResult visitThisExpr(JmmNode node, Void unused) {
        return new OllirExprResult("this." + table.getClassName());
    }

    private OllirExprResult visitNegation(JmmNode node, Void unused) {
        OllirExprResult result = visit(node.getChild(0));
        String nextTemp = ollirTypes.nextTemp("tmp");
        String ollirType = ollirTypes.toOllirType(new Type("boolean", false));
        return new OllirExprResult(nextTemp + ollirType,
                result.getComputation() + nextTemp + ollirType + SPACE + ASSIGN +
                        ".bool !.bool " + result.getCode() + END_STMT);
    }

    private OllirExprResult visitRaw(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        var intType = types.getExprType(node);
        String ollirIntType = ollirTypes.toOllirType(intType);
        String name = switch (node.get("name")) {
            case "true" -> "1";
            case "false" -> "0";
            default -> node.get("name");
        };
        String code = name + ollirIntType;
        return new OllirExprResult(code);
    }

    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        var lhs = visit(node.getChild(0));
        String op = node.get("op");
        var rhs = visit(node.getChild(1));

        String code;
        StringBuilder computation = new StringBuilder();
        // code to compute the children
        computation.append(lhs.getComputation());
        computation.append(rhs.getComputation());

        // code to compute self
        Type resType = types.getExprType(node);
        String resOllirType = ollirTypes.toOllirType(resType);

        JmmNode assign = node.getParent();
        JmmNode left = node.getChild(0);
        JmmNode right = node.getChild(1);
        boolean iincCase1 = assign.getKind().equals("AssignStmt") && op.equals("+") &&
                left.getKind().equals("VarRefExpr") && assign.get("variable").equals(left.get("name")) &&
                right.getKind().equals("IntegerLiteral"); // variable = variable + constant
        boolean iincCase2 = assign.getKind().equals("AssignStmt") && op.equals("+") &&
                right.getKind().equals("VarRefExpr") && assign.get("variable").equals(right.get("name")) &&
                left.getKind().equals("IntegerLiteral"); // variable = constant + variable

        if (iincCase1 || iincCase2) {
            code = SPACE + left.get("name") + ".i32" + SPACE + op + resOllirType + SPACE
                    + right.get("name") + ".i32";
        }
        else if (Objects.equals(op, "&&")) { // && case
            String then = ollirTypes.nextTemp("then");
            computation.append("if (").append(lhs.getCode()).append(") goto ")
                    .append(then).append(END_STMT);
            String andTmp = ollirTypes.nextTemp("andTmp");
            code = andTmp + resOllirType;
            computation.append(andTmp).append(resOllirType).append(SPACE).append(ASSIGN).
                    append(resOllirType).append(SPACE).append("0").append(resOllirType).append(END_STMT);
            String endif = ollirTypes.nextTemp("endif");
            computation.append("goto ").append(endif).append(END_STMT);
            computation.append(then).append(":\n");
            computation.append(andTmp).append(resOllirType).append(SPACE).append(ASSIGN)
                    .append(resOllirType).append(SPACE).append(rhs.getCode()).append(END_STMT);
            computation.append(endif).append(":\n");
        } else {
            code = ollirTypes.nextTemp("tmp") + resOllirType;

            computation.append(code).append(SPACE)
                    .append(ASSIGN).append(resOllirType).append(SPACE)
                    .append(lhs.getCode()).append(SPACE);

            Type type = types.getExprType(node);
            computation.append(op).append(ollirTypes.toOllirType(type)).append(SPACE)
                    .append(rhs.getCode()).append(END_STMT);
        }

        return new OllirExprResult(code, computation);
    }


    private OllirExprResult visitVarRef(JmmNode node, Void unused) {

        types.setCurrentMethod(currentMethod);
        var id = node.get("name");
        Type type = types.getExprType(node);
        String ollirType = !types.inImports(id) ? ollirTypes.toOllirType(type) : ollirTypes.toOllirType(new Type("import", false));
        String code = id + ollirType;
        if (types.isField(id)) {
            var nextTemp = ollirTypes.nextTemp("tmp");
            String computation = nextTemp + ollirType + SPACE + ASSIGN + ollirType + " " + "getfield(this, " + code + ")" + ollirType + END_STMT;
            code = nextTemp + ollirType;
            return new OllirExprResult(code, computation);
        }

        return new OllirExprResult(code);
    }

    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        StringBuilder code = new StringBuilder();
        StringBuilder computation_others = new StringBuilder();
        StringBuilder computation_this = new StringBuilder();
        // when an auxiliary variable is needed
        var parent = node.getParent();
        while (Objects.equals(parent.getKind(), "ParenthesizedExpr")) {
            parent = parent.getParent();
        }
        var varName = visit(node.getChild(0));
        computation_this.append(varName.getComputation());
        String methodName = node.get("method");
        // varArgs case
        List<Symbol> parameters = table.getParameters(methodName);
        List<JmmNode> arguments = node.getChildren(EXPR).subList(1, node.getChildren(EXPR).size());
        boolean varArgsExists = parameters != null && !parameters.isEmpty() &&
                parameters.getLast().getType().getName().equals("varArgs");
        String nextTemp = "";
        String ollirType = "";
        if (varArgsExists) {
            int size = arguments.size() - parameters.size() + 1;
            nextTemp = ollirTypes.nextTemp("tmp");
            ollirType = ollirTypes.toOllirType(parameters.getLast().getType());
            computation_others.append(nextTemp).append(ollirType).append(SPACE).append(ASSIGN)
                    .append(ollirType).append(" new(array, ").append(size).append(".i32)").append(ollirType).append(END_STMT);
        }
        // visit arguments
        StringBuilder comp_temp = new StringBuilder();
        for (JmmNode argument : arguments) {
            var result = visit(argument);
            if (varArgsExists && argument.getIndexOfSelf() - 1 >= parameters.size() - 1) {
                if (argument.getIndexOfSelf() - 1 == parameters.size() - 1)
                    comp_temp.append(", ").append(nextTemp).append(ollirType);
                String type = ".i32"; // it's always .i32 in this case
                computation_others.append(result.getComputation());
                computation_others.append(nextTemp).append("[").append(argument.getIndexOfSelf() - parameters.size())
                        .append(type).append("]").append(type).append(SPACE).append(ASSIGN).append(type)
                        .append(SPACE).append(result.getCode()).append(type).append(END_STMT);
            } else {
                comp_temp.append(", ").append(result.getCode());
                computation_others.append(result.getComputation());
            }
        }
        comp_temp.append(")");
        // prepend invoke (because tmp assigned to it must be the last)
        if (!Objects.equals("ExpressionStmt", parent.getKind())) {
            nextTemp = ollirTypes.nextTemp("tmp");
            ollirType = ollirTypes.toOllirType(types.getExprType(node));
            if (Objects.equals(parent.getKind(), "AssignStmt")) {
                ollirType = ollirTypes.toOllirType(types.getVarType(parent.get("variable")));
            }
            code.append(nextTemp).append(ollirType);
            computation_this.append(nextTemp).append(ollirType).append(SPACE).append(ASSIGN).append(ollirType).append(SPACE);
        }
        // build invoke
        var childType = types.getExprType(node.getChild(0)).getName();
        if (Objects.equals(childType, table.getClassName()) ||
                (types.inImports(childType) && types.isDeclared(node.getChild(0)))) {
            computation_this.append("invokevirtual(").append(varName.getCode()).append(", \"").append(methodName).append("\"");
        } else {
            String tmp = varName.getCode().substring(0, varName.getCode().length() - 2); // remove .V
            computation_this.append("invokestatic(").append(tmp).append(", \"").append(methodName).append("\"");
        }
        computation_this.append(comp_temp);
        // build return type
        if (types.methodInClass(methodName)) {
            computation_this.append(ollirTypes.toOllirType(table.getReturnType(methodName)));
        } else if (Objects.equals(parent.getKind(), "AssignStmt")) {
            computation_this.append(ollirTypes.toOllirType(types.getVarType(parent.get("variable"))));
        } else {
            computation_this.append(ollirTypes.toOllirType(new Type("import", false)));
        }

        return new OllirExprResult(code.toString(),
                new StringBuilder(computation_others).append(computation_this).append(END_STMT));
    }

    private OllirExprResult visitNewIntArray(JmmNode node, Void unused) {
        var varName = visit(node.getChild(0));
        String tmp = ollirTypes.nextTemp("tmp");
        StringBuilder computation = new StringBuilder();
        computation.append(varName.getComputation());
        computation.append(tmp).append(".array.i32").append(SPACE).append(ASSIGN).append(".array.i32 new(array, ").append(varName.getCode()).append(").array.i32").append(END_STMT);
        return new OllirExprResult(tmp + ".array.i32", computation);
    }

    private OllirExprResult visitArrayLength(JmmNode node, Void unused) {
        var varName = visit(node.getChild(0));
        String tmp = ollirTypes.nextTemp("tmp");
        StringBuilder computation = new StringBuilder();
        computation.append(varName.getComputation());
        computation.append(tmp).append(".i32").append(SPACE).append(ASSIGN).append(".i32 arraylength(").append(varName.getCode()).append(").i32").append(END_STMT);
        return new OllirExprResult(tmp + ".i32", computation);
    }

    private OllirExprResult visitArrayAccess(JmmNode node, Void unused) {
        var arrayChild = visit(node.getChild(0)); // code: a.array.i32
        var indexChild = visit(node.getChild(1)); // code: 0.i32
        StringBuilder computation = new StringBuilder(indexChild.getComputation());
        String tmp = ollirTypes.nextTemp("tmp") + ".i32";
        computation.append(tmp).append(SPACE).append(ASSIGN).append(".i32 ").append(arrayChild.getCode()).append("[").append(indexChild.getCode()).append("]").append(".i32").append(END_STMT);
        return new OllirExprResult(tmp, computation);
    }

    private OllirExprResult visitArrayInitializer(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();
        String tmp = ollirTypes.nextTemp("tmp");
        String type = ".array.i32"; // no need to compute via toOllirType
        List<JmmNode> children = node.getChildren(EXPR);
        computation.append(tmp).append(type).append(SPACE).append(ASSIGN).append(type).append(" new(array, ")
                .append(children.size()).append(".i32").append(")").append(type).append(END_STMT);
        for (JmmNode child : children) {
            OllirExprResult result = visit(child);
            computation.append(result.getComputation());
            computation.append(tmp).append("[").append(child.getIndexOfSelf()).append(".i32").append("]").append(SPACE)
                    .append(ASSIGN).append(".i32").append(SPACE).append(result.getCode()).append(END_STMT);
        }
        return new OllirExprResult(tmp + type, computation);
    }

    private OllirExprResult visitNewObject(JmmNode node, Void unused) {
        String objectName = "." + node.get("name");
        String nextTemp = ollirTypes.nextTemp("tmp");
        String code = nextTemp + objectName;
        StringBuilder computation = new StringBuilder(nextTemp + objectName + SPACE + ASSIGN + objectName + " new(" + objectName.substring(1) + ")" + objectName + END_STMT);
        computation.append("invokespecial(").append(nextTemp).append(objectName).append(", \"").append("<init>\").V").append(END_STMT);
        return new OllirExprResult(code, computation);
    }

    /**
     * Default visitor. Visits every child node and return an empty result.
     *
     */
    private OllirExprResult defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return OllirExprResult.EMPTY;
    }

}
