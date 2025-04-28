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


    public static String evaluate(String leftOperand, String operator, String rightOperand) {
        int left = Integer.parseInt(leftOperand);
        int right = Integer.parseInt(rightOperand);
        int result;

        switch (operator) {
            case "&&" -> result = (left == right) ? 1 : 0;
            case "+" -> result = left + right;
            case "-" -> result = left - right;
            case "*" -> result = left * right;
            case "/" -> {
                if (right != 0) result = left / right;
                else throw new ArithmeticException("Divide by zero");
            }
            default  -> throw new IllegalArgumentException("Unknown operator: " + operator);
        }

        return String.valueOf(result);
    }

    @Override
    protected void buildVisitor() {
        addVisit(BINARY_EXPR, this::visitBinaryExpr);
        setDefaultVisit((node, unused) -> null);
    }

    private Void visitBinaryExpr(JmmNode node, Void unused) {
        JmmNode lhs = node.getChild(0);
        JmmNode rhs = node.getChild(1);

        if (Objects.equals(lhs.getKind(), "IntegerLiteral") &&
                Objects.equals(rhs.getKind(), "IntegerLiteral")) {
            String left = lhs.get("name");
            String operator = node.get("op");
            String right = rhs.get("name");
            if (List.of("<", ">", "||").contains(operator)) {
                return null;
            }
            changed.set(true);
            String result = evaluate(left, operator, right);
            JmmNode newNode = new JmmNodeImpl(List.of("IntegerLiteral"));
            newNode.put("name", result);
            node.replace(newNode);
        }

        return null;
    }
}
