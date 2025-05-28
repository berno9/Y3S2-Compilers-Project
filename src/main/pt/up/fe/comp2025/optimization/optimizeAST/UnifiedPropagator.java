package pt.up.fe.comp2025.optimization.optimizeAST;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static pt.up.fe.comp2025.ast.Kind.*;

public class UnifiedPropagator extends PreorderJmmVisitor<Void, Void> {

    private final Map<String, String> constantValues = new HashMap<>();
    private final Map<String, String> knownCopies = new HashMap<>();
    private final Set<JmmNode> processedNodes = new HashSet<>();
    private final AtomicBoolean changed;

    public UnifiedPropagator(AtomicBoolean changed) {
        this.changed = changed;
    }

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(VAR_REF_EXPR, this::visitVarRefExpr);
        addVisit(BINARY_EXPR, this::visitBinaryExpr);
        setDefaultVisit((node, unused) -> null);
    }

    private Void visitMethodDecl(JmmNode node, Void unused) {
        constantValues.clear();
        knownCopies.clear();
        processedNodes.clear();
        return null;
    }

    private Void visitAssignStmt(JmmNode node, Void unused) {
        String target = node.get("variable");
        JmmNode rhs = node.getChild(0);

        if (Objects.equals(rhs.getKind(), "IntegerLiteral")
                || Objects.equals(rhs.getKind(), "Boolean")) {
            constantValues.put(target, rhs.get("name"));
            knownCopies.remove(target);
        }
        else if (rhs.getKind().equals("VarRefExpr")) {
            String sourceVar = rhs.get("name");
            String rootSource = getRootSource(sourceVar);

            if (constantValues.containsKey(rootSource)) {
                constantValues.put(target, constantValues.get(rootSource));
            } else {
                knownCopies.put(target, rootSource);
                constantValues.remove(target);
            }
        }
        else {
            constantValues.remove(target);
            knownCopies.remove(target);
        }

        return null;
    }

    private Void visitVarRefExpr(JmmNode node, Void unused) {
        if (List.of("IfElseStmt", "WhileStmt").contains(node.getParent().getKind())
                || processedNodes.contains(node)) {
            return null;
        }

        String name = node.get("name");
        String rootSource = getRootSource(name);

        if (constantValues.containsKey(rootSource)) {
            String constantValue = constantValues.get(rootSource);
            changed.set(true);
            JmmNode newNode = makeNodeInstance(constantValue);
            newNode.put("name", constantValue);
            node.replace(newNode);
            processedNodes.add(newNode);
        } else if (!rootSource.equals(name)) {
            changed.set(true);
            JmmNode newNode = new JmmNodeImpl(List.of("VarRefExpr"));
            newNode.put("name", rootSource);
            node.replace(newNode);
            processedNodes.add(newNode);
        }

        processedNodes.add(node);
        return null;
    }

    private Void visitBinaryExpr(JmmNode node, Void unused) {
        if (Objects.equals("WhileStmt", node.getParent().getKind())
                || processedNodes.contains(node)) {
            return null;
        }

        JmmNode lhs = node.getChild(0);
        JmmNode rhs = node.getChild(1);
        if (Objects.equals(lhs.getKind(), "IntegerLiteral") &&
                Objects.equals(rhs.getKind(), "IntegerLiteral") ||
                Objects.equals(lhs.getKind(), "Boolean") && Objects.equals(rhs.getKind(), "Boolean")) {

            String left = lhs.get("name");
            String operator = node.get("op");
            String right = rhs.get("name");

            try {
                String result = evaluate(left, operator, right);
                changed.set(true);
                JmmNode newNode = makeNodeInstance(result);
                newNode.put("name", result);
                node.replace(newNode);
                processedNodes.add(newNode);
            } catch (Exception e) {
                // If evaluation fails, don't optimize
            }
        }

        processedNodes.add(node);
        return null;
    }

    private String getRootSource(String varName) {
        String current = varName;
        Set<String> visited = new HashSet<>();

        while (knownCopies.containsKey(current) && !visited.contains(current)) {
            visited.add(current);
            current = knownCopies.get(current);
        }
        return current;
    }

    private JmmNodeImpl makeNodeInstance(String value) {
        return (value.equals("true") || value.equals("false"))
                ? new JmmNodeImpl(List.of("Boolean"))
                : new JmmNodeImpl(List.of("IntegerLiteral"));
    }

    private static String evaluate(String leftOperand, String operator, String rightOperand) {
        switch (operator) {
            case "&&":
                return (leftOperand.equals("false") || rightOperand.equals("false")) ? "false" : "true";
            case "<":
                return Integer.parseInt(leftOperand) < Integer.parseInt(rightOperand) ? "true" : "false";
        }

        int left = Integer.parseInt(leftOperand);
        int right = Integer.parseInt(rightOperand);
        int result;
        switch (operator) {
            case "+" -> result = left + right;
            case "-" -> result = left - right;
            case "*" -> result = left * right;
            case "/" -> {
                if (right != 0) result = left / right;
                else throw new ArithmeticException("Divide by zero");
            }
            default -> throw new IllegalArgumentException("Unknown operator: " + operator);
        }

        return String.valueOf(result);
    }
}