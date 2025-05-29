package pt.up.fe.comp2025.optimization.optimizeAST;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static pt.up.fe.comp2025.ast.Kind.*;

public class ForwardPropagator extends PreorderJmmVisitor<Void, Void> {

    private final Map<String, String> knownCopies = new HashMap<>();
    private final AtomicBoolean changed;

    public ForwardPropagator(AtomicBoolean changed) {
        this.changed = changed;
    }

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(VAR_REF_EXPR, this::visitVarRefExpr);
        setDefaultVisit((n, u) -> null);
    }

    private Void visitMethodDecl(JmmNode node, Void unused) {
        knownCopies.clear();
        return null;
    }

    private Void visitAssignStmt(JmmNode node, Void unused) {
        String target = node.get("variable");
        JmmNode rhs = node.getChild(0);

        if (rhs.getKind().equals("VarRefExpr")) {
            String rootSource = rhs.get("name");
            while (knownCopies.containsKey(rootSource)) {
                rootSource = knownCopies.get(rootSource);
            }

            knownCopies.put(target, rootSource);
        } else {
            knownCopies.remove(target);
        }

        return null;
    }

    private Void visitVarRefExpr(JmmNode node, Void unused) {
        if (List.of("IfElseStmt", "WhileStmt").contains(node.getParent().getKind())) {
            knownCopies.remove(node.get("name"));
            return null;
        }

        String name = node.get("name");

        while (knownCopies.containsKey(name)) {
            name = knownCopies.get(name);
        }

        if (!name.equals(node.get("name"))) {
            changed.set(true);
            JmmNode newNode = new JmmNodeImpl(List.of("VarRefExpr"));
            newNode.put("name", name);
            node.replace(newNode);
        }

        return null;
    }
}
