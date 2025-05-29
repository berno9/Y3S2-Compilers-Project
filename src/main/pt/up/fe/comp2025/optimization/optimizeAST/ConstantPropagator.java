package pt.up.fe.comp2025.optimization.optimizeAST;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import static pt.up.fe.comp2025.ast.Kind.*;

public class ConstantPropagator extends PreorderJmmVisitor<Void, Void> {

    protected final Map<String, String> constantValues = new HashMap<>();
    private final AtomicBoolean changed;

    public ConstantPropagator(AtomicBoolean changed) {
        this.changed = changed;
    }

    private JmmNodeImpl makeNodeInstance(String value) {
        return (value.equals("true") || value.equals("false"))
                ? new JmmNodeImpl(List.of("Boolean"))
                : new JmmNodeImpl(List.of("IntegerLiteral"));
    }

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(VAR_REF_EXPR, this::visitVarRefExpr);
        setDefaultVisit((node, unused) -> null);
    }

    private Void visitMethodDecl(JmmNode node, Void unused) {
        constantValues.clear();
        return null;
    }

    private Void visitAssignStmt(JmmNode node, Void unused) {
        String lhs = node.get("variable");
        JmmNode rhs = node.getChild(0);

        if (Objects.equals(rhs.getKind(), "IntegerLiteral") || Objects.equals(rhs.getKind(), "Boolean")) {
            constantValues.put(lhs, rhs.get("name"));
        } else {
            constantValues.remove(lhs);
        }

        return null;
    }

    private Void visitVarRefExpr(JmmNode node, Void unused) {
        if (List.of("IfElseStmt", "WhileStmt").contains(node.getParent().getKind())) {
            constantValues.remove(node.get("name"));
            return null;
        }

        String name = node.get("name");
        if (constantValues.containsKey(name)) {
            changed.set(true);
            JmmNode newNode = makeNodeInstance(constantValues.get(name));
            newNode.put("name", constantValues.get(name));
            node.replace(newNode);
        }
        return null;
    }

}
