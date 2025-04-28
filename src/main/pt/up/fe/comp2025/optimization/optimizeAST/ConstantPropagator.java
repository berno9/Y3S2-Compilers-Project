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

        if (Objects.equals(rhs.getKind(), "IntegerLiteral")) {
            constantValues.put(lhs, rhs.get("name"));
        } else {
            constantValues.remove(lhs);
        }

        return null;
    }

    private Void visitVarRefExpr(JmmNode node, Void unused) {
        String name = node.get("name");
        if (constantValues.containsKey(name)) {
            changed.set(true);
            JmmNode newNode = new JmmNodeImpl(List.of("IntegerLiteral"));
            newNode.put("name", constantValues.get(name));
            node.replace(newNode);
        }
        return null;
    }

}
