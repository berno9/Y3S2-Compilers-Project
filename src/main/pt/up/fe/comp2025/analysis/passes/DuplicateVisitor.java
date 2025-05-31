package pt.up.fe.comp2025.analysis.passes;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;

import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.analysis.AnalysisVisitor;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.comp2025.utils.ReportUtils;

import java.util.*;

import static pt.up.fe.comp2025.ast.Kind.*;
import static pt.up.fe.comp2025.ast.TypeUtils.getBeforeLastImport;
import static pt.up.fe.comp2025.ast.TypeUtils.getLastImport;

public class DuplicateVisitor extends AnalysisVisitor {

    @Override
    protected void buildVisitor() {
        addVisit(PROGRAM, this::checkImports);
        addVisit(CLASS_DECL, this::checkFieldsAndMethods);
        addVisit(METHOD_DECL, this::checkParamsAndLocals);
    }

    private Void checkImports(JmmNode rootNode, SymbolTable symbolTable) {
        List<String> imports = new ArrayList<>(symbolTable.getImports());
        Set<String> literalImports = new HashSet<>();
        Map<String, String> shortNameToPackage = new HashMap<>();
        for (String imp : imports) {
            if (!literalImports.add(imp)) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        rootNode,
                        "Import '" + imp + "' is duplicated."
                ));
            }
            String shortName     = getLastImport(imp);
            String packagePrefix = getBeforeLastImport(imp);
            if (shortNameToPackage.containsKey(shortName)) {
                String prevPrefix = shortNameToPackage.get(shortName);
                if (!prevPrefix.equals(packagePrefix)) {
                    addReport(ReportUtils.buildErrorReport(
                            Stage.SEMANTIC,
                            rootNode,
                            "Ambiguous imports: both '" + prevPrefix + "." + shortName
                                    + "' and '" + packagePrefix + "." + shortName + "' refer to '" + shortName + "'."
                    ));
                }
            } else {
                shortNameToPackage.put(shortName, packagePrefix);
            }
        }
        return null;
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
        TypeUtils typeutils = new TypeUtils(methodNode.get("funcName"), symbolTable);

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
        for (JmmNode local : methodNode.getChildren(VAR_DECL)) { // locals must be distinct from themselves and params
            boolean isField = typeutils.isField(local.get("fieldName"));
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
                        "Variable already declared in method parameters or is local: " + local.get("fieldName")
                ));
                break;
            }
        }
        return null;
    }
}
