package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.List;
import java.util.Objects;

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
        addVisit(NEW_OBJECT, this::visitNewObject);
//        setDefaultVisit(this::defaultVisit);
    }

    private OllirExprResult visitRaw(JmmNode node, Void unused) {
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

        types.setCurrentMethod(currentMethod);
        var id = node.get("name");
        Type type = types.getExprType(node);
        String ollirType = !types.inImports(id) ? ollirTypes.toOllirType(type) : ollirTypes.toOllirType(new Type("import", false));
        String code = id + ollirType;

        if (Objects.equals(node.getParent().getKind(), "AssignStmt") &&
            table.getFields().stream().anyMatch(f -> f.getName().equals(id))) {
            var nextTemp = ollirTypes.nextTemp("tmp") + ".i32";
            String computation = nextTemp + " " + ASSIGN + ollirType + " " + "getField(this, " + code + ")" + ollirType + END_STMT;
            code = nextTemp + ollirType;
            return new OllirExprResult(code, computation);
        }

        return new OllirExprResult(code);
    }

    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        StringBuilder call = new StringBuilder(); // temporary for computation
        StringBuilder code = new StringBuilder();
        StringBuilder computation = new StringBuilder();
        String methodName = node.get("method");
        var varName = visit(node.getChild(0));
        if (Objects.equals(node.getParent().getKind(), "ArrayAccess")) { // method calls inside array accesses can only use methods from class
            String nextTemp = ollirTypes.nextTemp("tmp");
            String ollirType = ollirTypes.toOllirType(types.getExprType(node));
            code.append(nextTemp).append(ollirType);
            call.append(nextTemp).append(ollirType).append(" ").append(ASSIGN).append(ollirType).append(" ");
            call.append("invokevirtual(").append(varName.getCode()).append(", \"").append(methodName).append("\"");
        } else {
            String tmp = varName.getCode().substring(0, varName.getCode().length() - 2); // remove .V
            call.append("invokestatic(").append(tmp).append(", \"").append(methodName).append("\"");
        }
        List<JmmNode> params = node.getChildren(EXPR).subList(1, node.getChildren(EXPR).size());
        for (JmmNode param : params) {
            var result = visit(param);
            call.append(", ").append(result.getCode());
            computation.append(result.getComputation()).append("\n");
        }
        call.append(")");
        if (table.getReturnType(methodName) != null) {
            call.append(ollirTypes.toOllirType(table.getReturnType(methodName)));
        } else { // if return type is unknown, it's of import type
            call.append(ollirTypes.toOllirType(new Type("import", false)));
        }
        computation.append(call).append(END_STMT);
        return new OllirExprResult(code.toString(), computation);
    }

    private OllirExprResult visitNewIntArray(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        var varName = visit(node.getChild(0));
        String tmp = ollirTypes.nextTemp("tmp");
        StringBuilder computation = new StringBuilder();
        computation.append(varName.getComputation());
        computation.append(tmp).append(".array.i32 ").append(ASSIGN).append(".array.i32 new(array, ").append(varName.getCode()).append(").array.i32").append(END_STMT);
        return new OllirExprResult(tmp + ".array.i32", computation);
    }

    private OllirExprResult visitArrayLength(JmmNode node, Void unused) {
        types.setCurrentMethod(currentMethod);
        var varName = visit(node.getChild(0));
        String tmp = ollirTypes.nextTemp("tmp");
        StringBuilder computation = new StringBuilder();
        computation.append(varName.getComputation());
        computation.append(tmp).append(".i32 ").append(ASSIGN).append(".i32 arraylength(").append(varName.getCode()).append(").i32").append(END_STMT);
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

    private OllirExprResult visitNewObject(JmmNode node, Void unused) {
        String objectName = "." + node.get("name");
        String nextTemp = ollirTypes.nextTemp("tmp");
        String code = nextTemp + objectName;
        StringBuilder computation = new StringBuilder(nextTemp + objectName + " " + ASSIGN + objectName + " new(" + objectName.substring(1) + ")" + objectName + END_STMT);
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
