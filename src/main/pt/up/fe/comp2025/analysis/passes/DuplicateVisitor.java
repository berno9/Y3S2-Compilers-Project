package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.utils.ReportUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static pt.up.fe.comp2025.ast.Kind.*;
import static pt.up.fe.comp2025.ast.TypeUtils.*;

public class DuplicateVisitor extends AnalysisVisitor {

    @Override
    protected void buildVisitor() {
        addVisit(CLASS_DECL, this::checkFieldsAndMethods);
        addVisit(METHOD_DECL, this::checkParamsAndLocals);
    }

    private Void checkFieldsAndMethods(JmmNode classNode, SymbolTable symbolTable) {
        Set<String> seenFields = new HashSet<>();
        for (JmmNode field : classNode.getChildren(VAR_DECL)) {
            if (!seenFields.add(field.get("fieldName"))) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        classNode,
                        "Duplicate field: " + field.get("fieldName")
                ));
                break;
            }
        }
        Set<String> seenMethods = new HashSet<>();
        for (JmmNode method : classNode.getChildren(METHOD_DECL)) {
            if (!seenMethods.add(method.get("funcName"))) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        classNode,
                        "Duplicate method: " + method.get("funcName")
                ));
                break;
            }
        }
        return null;
    }

    private Void checkParamsAndLocals(JmmNode methodNode, SymbolTable symbolTable) {
        Set<String> seenParams = new HashSet<>();
        for (JmmNode param : methodNode.getChildren(PARAM)) {
            if (!seenParams.add(param.get("paramName"))) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        methodNode,
                        "Duplicate param: " + param.get("paramName")
                ));
                break;
            }
        }
        for (JmmNode local : methodNode.getChildren(VAR_DECL)) { // locals must be distinct from params
            boolean isField = symbolTable.getFields().stream().anyMatch(f -> f.getName().equals(local.get("fieldName")));
            if (Objects.equals(methodNode.get("funcName"), "main") && isField) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        methodNode,
                        "Field in main function is not allowed: " + local.get("fieldName")
                ));
                break;
            }
            if (!seenParams.add(local.get("fieldName"))) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        methodNode,
                        "Locals variable with same name: " + local.get("fieldName")
                ));
                break;
            }
        }
        return null;
    }
}
