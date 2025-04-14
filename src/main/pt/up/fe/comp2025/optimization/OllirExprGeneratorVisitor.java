package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.ArrayList;
import java.util.List;

import static pt.up.fe.comp2025.ast.Kind.*;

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


    public OllirExprGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
    }

    public OllirExprGeneratorVisitor(String method, SymbolTable table) {
        this.currentMethod = method;
        this.table = table;
        this.types = new TypeUtils(method, table);
        this.ollirTypes = new OptUtils(types);
    }

    public void setCurrentMethod(String method) {
        this.currentMethod = method;
    }

    @Override
    protected void buildVisitor() {
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        addVisit(BINARY_EXPR, this::visitBinExpr);
        addVisit(INTEGER_LITERAL, this::visitRaw);
        addVisit(BOOLEAN, this::visitRaw);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit(NEW_INT_ARRAY, this::visitNewIntArray);
        addVisit(ARRAY_LENGTH, this::visitArrayLength);
        addVisit(ARRAY_ACCESS, this::visitArrayAccess);
//        setDefaultVisit(this::defaultVisit);
    }

    private OllirExprResult visitRaw(JmmNode node, Void unused) {
        var intType = types.getExprType(node);
        String ollirIntType = ollirTypes.toOllirType(intType);
        String code = node.get("name") + ollirIntType;
        return new OllirExprResult(code);
    }

    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();

        // code to compute the children
        computation.append(lhs.getComputation());
        computation.append(rhs.getComputation());

        // code to compute self
        Type resType = types.getExprType(node);
        String resOllirType = ollirTypes.toOllirType(resType);
        String code = ollirTypes.nextTemp("tmp") + resOllirType;

        computation.append(code).append(SPACE)
                .append(ASSIGN).append(resOllirType).append(SPACE)
                .append(lhs.getCode()).append(SPACE);

        Type type = types.getExprType(node);
        computation.append(node.get("op")).append(ollirTypes.toOllirType(type)).append(SPACE)
                .append(rhs.getCode()).append(END_STMT);

        return new OllirExprResult(code, computation);
    }


    private OllirExprResult visitVarRef(JmmNode node, Void unused) {

        var id = node.get("name");
        types.setCurrentMethod(currentMethod);
        Type type = types.getExprType(node);
        String ollirType = !types.inImports(id) ? ollirTypes.toOllirType(type) : ollirTypes.toOllirType(new Type("import", false));
        String code = id + ollirType;

        return new OllirExprResult(code);
    }

    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        String varName = node.getChild(0).get("name");
        String methodName = node.get("method");
        StringBuilder code = new StringBuilder("invokestatic(" + varName + ", \"" + methodName + "\"");
        StringBuilder computation = new StringBuilder();
        List<JmmNode> params = node.getChildren(EXPR).subList(1, node.getChildren(EXPR).size());
        for (JmmNode param : params) {
            var result = visit(param);
            code.append(", ");
            code.append(result.getCode());
            computation.append(result.getComputation()).append("\n");
        }
        code.append(")");
        if (table.getReturnType(methodName) != null) {
            code.append(ollirTypes.toOllirType(table.getReturnType(methodName)));
        } else { // if return type is unknown, it's of import type
            code.append(ollirTypes.toOllirType(new Type("import", false)));
        }
        return new OllirExprResult(code.toString(), computation);
    }

    private OllirExprResult visitNewIntArray(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        var varName = visit(node.getChild(0));
        String tmp = ollirTypes.nextTemp("tmp");
        StringBuilder computation = new StringBuilder();
        computation.append(varName.getComputation());
        computation.append(tmp).append(".array.i32 ").append(ASSIGN).append(" .array.i32 new(array, ").append(varName.getCode()).append(".i32).array.i32").append(END_STMT);
        return new OllirExprResult(tmp + ".array.i32", computation);
    }

    private OllirExprResult visitArrayLength(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        var varName = visit(node.getChild(0));
        String tmp = ollirTypes.nextTemp("tmp");
        StringBuilder computation = new StringBuilder();
        computation.append(varName.getComputation());
        computation.append(tmp).append(".i32 ").append(ASSIGN).append(" .i32 arraylength(").append(varName.getCode()).append(".array.i32).i32").append(END_STMT);
        return new OllirExprResult(tmp + ".i32", computation);
    }

    private OllirExprResult visitArrayAccess(JmmNode node, Void unused) {
        var arrayChild = visit(node.getChild(0)); // code: a.array.i32
        var indexChild = visit(node.getChild(1)); // code: 0.i32
        StringBuilder computation = new StringBuilder(indexChild.getComputation());
        String tmp = ollirTypes.nextTemp("tmp") + ".i32";
        computation.append(tmp).append(ASSIGN).append(".i32 ").append(arrayChild.getCode()).append("[").append(indexChild.getCode()).append("]").append(".i32").append(END_STMT);
        return new OllirExprResult(tmp, computation);
    }

    /**
     * Default visitor. Visits every child node and return an empty result.
     *
     * @param node
     * @param unused
     * @return
     */
    private OllirExprResult defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return OllirExprResult.EMPTY;
    }

}
