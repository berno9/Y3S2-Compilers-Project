package pt.up.fe.comp2025.optimization.optimizeAST;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import pt.up.fe.comp.jmm.ast.PreorderJmmVisitor;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import static pt.up.fe.comp2025.ast.Kind.*;

public class BinaryPropagator extends PreorderJmmVisitor<Void, Void> {

    private final AtomicBoolean changed;

    public BinaryPropagator(AtomicBoolean changed) {
        this.changed = changed;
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

    private JmmNodeImpl makeNodeInstance(String value) {
        return (value.equals("true") || value.equals("false"))
                ? new JmmNodeImpl(List.of("Boolean"))
                : new JmmNodeImpl(List.of("IntegerLiteral"));
    }

    @Override
    protected void buildVisitor() {
        addVisit(BINARY_EXPR, this::visitBinaryExpr);
        setDefaultVisit((node, unused) -> null);
    }

    private Void visitBinaryExpr(JmmNode node, Void unused) {
        if (Objects.equals("WhileStmt", node.getParent().getKind())) {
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
            } catch (Exception e) {
                // If evaluation fails, don't optimize
            }
        }

        return null;
    }
}
