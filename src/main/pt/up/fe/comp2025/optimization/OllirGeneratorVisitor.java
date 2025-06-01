package pt.up.fe.comp2025.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.specs.util.utilities.StringLines;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static pt.up.fe.comp2025.ast.Kind.*;
import static pt.up.fe.comp2025.ast.TypeUtils.getType;

/**
 * Generates OLLIR code from JmmNodes that are not expressions.
 */
public class OllirGeneratorVisitor extends AJmmVisitor<Void, String> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";
    private final String NL = "\n";
    private final String L_BRACKET = " {\n";
    private final String R_BRACKET = "}\n";


    private final SymbolTable table;
    private String currentMethod;

    private final TypeUtils types;
    private final OptUtils ollirTypes;

    private final OllirExprGeneratorVisitor exprVisitor;

    public OllirGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
        exprVisitor = new OllirExprGeneratorVisitor(table, this.ollirTypes);
    }

    @Override
    protected void buildVisitor() {

        addVisit(PROGRAM, this::visitProgram);
        addVisit(IMPORT_DECL, this::visitImportDecl);
        addVisit(IMPORT_NAME, this::visitImportName);
        addVisit(CLASS_DECL, this::visitClass);
        addVisit(VAR_DECL, this::visitVarDecl);
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(PARAM, this::visitParam);
        addVisit(RETURN_STMT, this::visitReturn);
        addVisit(IF_ELSE_STMT, this::visitCondition);
        addVisit(WHILE_STMT, this::visitWhile);
        addVisit(BLOCK_STMT, this::visitBlockStmt);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(EXPRESSION_STMT, this::visitExpression);
        addVisit(ARRAY_ASSIGN, this::visitArrayAssign);

//        setDefaultVisit(this::defaultVisit);
    }


    private String visitAssignStmt(JmmNode node, Void unused) {
        var rhs = exprVisitor.visit(node.getChild(0));

        StringBuilder code = new StringBuilder();

        var left = node.get("variable");
        Type thisType = types.getVarType(left);
        String typeString = ollirTypes.toOllirType(thisType);

        boolean noTmpNeeded = StringLines.getLines(rhs.getComputation()).size() == 1 &&
                !types.isField(left); // can't be field
        String new_computation;
        if (noTmpNeeded) {
            new_computation = rhs.getComputation().replaceFirst("^[^\\.]+", left);
            new_computation += NL;
        } else {
            new_computation = rhs.getComputation();
        }

        code.append(new_computation);

        var varCode = left + typeString;

        if (types.isField(left)) { // in this case tmp is needed so rhs code works properly
            code.append("putfield(this, ").append(varCode).append(", ").append(rhs.getCode()).append(").V")
                    .append(END_STMT).append(NL);
            return code.toString();
        }

        if (!noTmpNeeded) {
            code.append(varCode);
            code.append(SPACE);
            code.append(ASSIGN);
            code.append(typeString);
            code.append(SPACE);
            code.append(rhs.getCode());
            code.append(END_STMT);
        }

        return code.toString();
    }

    private String visitArrayAssign(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();

        var left = node.get("array");
        if (types.isField(left)) {
            String nextTemp = ollirTypes.nextTemp("tmp");
            String ollirType = ".array.i32";
            code.append(nextTemp).append(ollirType).append(SPACE).append(ASSIGN).append(ollirType).append(SPACE)
                    .append("getfield(this, ").append(left).append(ollirType).append(")").append(ollirType).append(END_STMT);
            left = nextTemp + ollirType;
        }
        var rhs = exprVisitor.visit(node.getChild(1));
        code.append(rhs.getComputation());
        //Type thisType = types.getVarType(left);
        //String typeString = ollirTypes.toOllirType(thisType);
        String typeString = ".i32";
        OllirExprResult inside = exprVisitor.visit(node.getChild(0));
        code.append(inside.getComputation());
        var lhs = left + "[" + inside.getCode() + "]" + typeString;
        code.append(lhs);

        code.append(SPACE);
        code.append(ASSIGN);
        code.append(typeString);
        code.append(SPACE);
        code.append(rhs.getCode());
        code.append(END_STMT);
        return code.toString();
    }

    private String visitReturn(JmmNode node, Void unused) {
        // TODO: Hardcoded for int type, needs to be expanded
        // doing
        Type retType = table.getReturnType(currentMethod);

        StringBuilder code = new StringBuilder();

        var expr = node.getNumChildren() > 0 ? exprVisitor.visit(node.getChild(0)) : OllirExprResult.EMPTY;


        code.append(expr.getComputation());
        code.append("ret");
        code.append(ollirTypes.toOllirType(retType));
        code.append(SPACE);

        code.append(expr.getCode());

        code.append(END_STMT);
        return code.toString();
    }


    private String visitParam(JmmNode node, Void unused) {

        var typeCode = ollirTypes.toOllirType(node.getChild(0));
        var id = node.get("paramName");

        return id + typeCode;
    }

    private String visitVarDecl(JmmNode node, Void unused) {
        var typeCode = ollirTypes.toOllirType(node.getChild(0));
        var id = node.get("fieldName");

        return ".field public " + id + typeCode + END_STMT;
    }


    private String visitMethodDecl(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder(".method ");

        boolean isPublic = node.getBoolean("isPublic", false);

        if (isPublic) {
            code.append("public ");
        }

        // name
        var name = node.get("funcName");
        currentMethod = name;
        this.types.setCurrentMethod(currentMethod);
        this.exprVisitor.setCurrentMethod(currentMethod);
        if (Objects.equals(name, "main")) {
            code.append("static ");
        }
        if (node.getChildren(PARAM).stream().
                anyMatch(p -> Objects.equals(getType(p.getChild(0)).getName(), "varArgs"))) {
            code.append("varargs ");
        }
        if (List.of("varargs", "final", "protected", "private", "ret").contains(name)) {
            code.append("\"").append(name).append("\"");
        } else {
            code.append(name);
        }


        // params
        code.append("(");
        if (Objects.equals(name, "main")) { // main has no parameter children
            code.append("args.array.String");
        } else {
            for (var param : node.getChildren(PARAM)) {
                var paramsCode = visit(param);
                code.append(paramsCode);
                code.append(", ");
            }
            if (!node.getChildren(PARAM).isEmpty()) {
                code.deleteCharAt(code.length() - 2);
                code.deleteCharAt(code.length() - 1);
            }
        }
        code.append(")");

        // append return type after params and before opening brackets
        var ret = ollirTypes.toOllirType(table.getReturnType(currentMethod));
        code.append(ret);

        code.append(L_BRACKET);

        // rest of its children stmts
        var stmtsCode = node.getChildren(STMT).stream()
                .map(this::visit)
                .collect(Collectors.joining("\n   ", "   ", ""));

        code.append(stmtsCode);

        // return type
        if (node.getChildren(RETURN_STMT).isEmpty()) {
            code.append("ret.V" + END_STMT);
        } else {
            node.getChildren(RETURN_STMT).stream().map(this::visit).forEach(code::append);
        }
        code.append(R_BRACKET);
        code.append(NL);
        return code.toString();
    }

    private String visitCondition(JmmNode node, Void unused) {
        var condition = exprVisitor.visit(node.getChild(0));
        String conditionStmt = visit(node.getChild(1));
        String elseStmt = visit(node.getChild(2));

        String conditionComp = condition.getComputation();
        String conditionCode = condition.getCode();
        StringBuilder code = new StringBuilder(conditionComp);
        String then = ollirTypes.nextTemp("then");
        code.append("if (").append(conditionCode).append(") goto ").append(then).append(END_STMT);
        code.append(elseStmt);
        String endif = ollirTypes.nextTemp("endif");
        code.append("goto ").append(endif).append(END_STMT);
        code.append(then).append(":\n");
        code.append(conditionStmt);
        code.append(endif).append(":\n");
        return code.toString();
    }

    private String visitWhile(JmmNode node, Void unused) {
        String whileString = ollirTypes.nextTemp("while");
        StringBuilder code = new StringBuilder(whileString + ":\n");
        var condition = exprVisitor.visit(node.getChild(0));
        var ollirType = ollirTypes.toOllirType(types.getExprType(node.getChild(0)));
        String conditionComp = condition.getComputation();
        String conditionCode = ollirType + SPACE + condition.getCode();
        code.append(conditionComp);
        String endif = ollirTypes.nextTemp("endif");
        code.append("if (!").append(conditionCode).append(") goto ").append(endif).append(END_STMT);
        String rest = visit(node.getChild(1));
        code.append(rest);
        code.append("goto ").append(whileString).append(END_STMT);
        code.append(endif).append(":\n");
        return code.toString();
    }

    private String visitBlockStmt(JmmNode node, Void unused) {
        StringBuilder code = new StringBuilder();
        node.getChildren().stream().map(this::visit).forEach(code::append);
        return code.toString();
    }

    private String visitClass(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        code.append(NL);
        code.append(table.getClassName());
        if (table.getSuper() != null) {
            code.append(" extends ").append(table.getSuper());
        }

        code.append(L_BRACKET);
        code.append(NL);
        code.append(NL);

        for (var child : node.getChildren(VAR_DECL)) {
            var result = visit(child);
            code.append(result);
        }

        code.append(NL);
        code.append(buildConstructor());
        code.append(NL);

        for (var child : node.getChildren(METHOD_DECL)) {
            var result = visit(child);
            code.append(result);
        }

        code.append(R_BRACKET);

        return code.toString();
    }

    private String buildConstructor() {

        return """
                .construct %s().V {
                    invokespecial(this, "<init>").V;
                }
                """.formatted(table.getClassName());
    }


    private String visitProgram(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        node.getChildren(IMPORT_DECL).stream().map(this::visit).forEach(child -> code.append("import ").append(child).append(END_STMT));
        node.getChildren(CLASS_DECL).stream().map(this::visit).forEach(code::append);

        // System.out.println("All code: " + code); // use for debugging
        return code.toString();
    }

    private String visitImportDecl(JmmNode importDecl, Void unused) {
        StringBuilder code = new StringBuilder();
        importDecl.getChildren().stream()
                .map(this::visit)
                .forEach(code::append);
        return code.toString();
    }

    private String visitImportName(JmmNode importName, Void unused) {
        return importName.getIndexOfSelf() == 0 ? importName.get("value")
                : "." + importName.get("value");
    }

    private String visitExpression(JmmNode node, Void unused) {
        var result = exprVisitor.visit(node.getChild(0));
        return result.getComputation() + result.getCode();
    }

    /**
     * Default visitor. Visits every child node and return an empty string.
     *
     */
    private String defaultVisit(JmmNode node, Void unused) {

        for (var child : node.getChildren()) {
            visit(child);
        }

        return "";
    }
}
