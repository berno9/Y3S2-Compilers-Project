package pt.up.fe.comp2025.symboltable;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.ast.TypeUtils;

import java.util.*;

import static pt.up.fe.comp2025.ast.Kind.*;
import static pt.up.fe.comp2025.ast.TypeUtils.*;

public class JmmSymbolTableBuilder {

    // In case we want to already check for some semantic errors during symbol table building.
    private List<Report> reports;
    private String className;
    private String superClassName;
    private List<String> imports;

    public List<Report> getReports() {
        return reports;
    }

    private static Report newError(JmmNode node, String message) {
        return Report.newError(
                Stage.SEMANTIC,
                node.getLine(),
                node.getColumn(),
                message,
                null);
    }

    public JmmSymbolTable build(JmmNode root) {
        //System.out.println("AST:\n" + root.toTree()); // use for debugging

        reports = new ArrayList<>();

        // Change the grammar after it supports more things inside the program
        imports = buildImports(root);
        var classDecl = root.getChildren(CLASS_DECL).getFirst(); // assuming one class

        //SpecsCheck.checkArgument(Kind.CLASS_DECL.check(classDecl), () -> "Expected a class declaration: " + classDecl);
        className = classDecl.get("className");
        superClassName = getSuperClassName(classDecl); // separate function to handle possible superClass non-existence

        var fields = buildFields(classDecl);
        var methods = buildMethods(classDecl);
        var returnTypes = buildReturnTypes(classDecl);
        var params = buildParams(classDecl);
        var locals = buildLocals(classDecl);

        return new JmmSymbolTable(className, superClassName, imports, fields, methods, returnTypes, params, locals);
    }

    private Type checkType(JmmNode typeNode, boolean isParam) {
        List<String> validTypes = new ArrayList<>(List.of("int", "boolean", "String"));
        if (isParam) {
            validTypes.add("varArgs");
        }
        Type newType = getType(typeNode);
        boolean lastImport = imports.stream().anyMatch(imp -> getLastImport(imp).equals(newType.getName()));
        if (!validTypes.contains(newType.getName()) &&
                !Objects.equals(newType.getName(), className) &&
                !Objects.equals(newType.getName(), superClassName) &&
                !lastImport) {
            reports.add(newError(typeNode, "Type doesn't exist."));
            return new Type("wrong", false);
        }
        return newType;
    }

    private List<String> buildImports(JmmNode root) {
        List<String> imports = new ArrayList<>();
        for (JmmNode child : root.getChildren(IMPORT_DECL)) {
            List<String> parts = new ArrayList<>(); // each import can have multiple parts
            for (JmmNode importPart : child.getChildren()) {
                parts.add(importPart.get("value"));
            }
            imports.add(String.join(".", parts));
        }
        return imports;
    }

    private String getSuperClassName(JmmNode classDecl) {
        String superClassName = null;
        try {
            superClassName = classDecl.getChild(0).get("superClassName");
        } catch (Exception e) {
            System.out.println("[WARNING] " + e.getMessage());
        }
        return superClassName;
    }

    private List<Symbol> buildFields(JmmNode classDecl) {
        List<Symbol> fields = new ArrayList<>();

        for (var field : classDecl.getChildren(VAR_DECL)) {
            String fieldName = field.get("fieldName");
            Type fieldType = checkType(field.getChild(0), false);
            fields.add(new Symbol(fieldType, fieldName));
        }
        return fields;
    }

    private List<String> buildMethods(JmmNode classDecl) {
        return classDecl.getChildren(METHOD_DECL).stream()
                .map(method -> method.get("funcName"))
                .toList();
    }

    private Map<String, Type> buildReturnTypes(JmmNode classDecl) {
        Map<String, Type> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var funcName = method.get("funcName");
            Type returnType;
            List<JmmNode> children = method.getChildren();
            Set<String> typeKinds = Set.of("Type", "VarArgsType", "BooleanType", "ArrayType", "UserDefinedType");
            if (!children.isEmpty() && typeKinds.contains(children.getFirst().getKind())) {
                returnType = checkType(children.getFirst(), false);
            } else {
                returnType = new Type("void", false); // Default return type for 'main'
            }
            map.put(funcName, returnType);
        }
        return map;
    }


    private Map<String, List<Symbol>> buildParams(JmmNode classDecl) {
        Map<String, List<Symbol>> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("funcName");
            var params = method.getChildren(PARAM).stream()
                    .map(param -> new Symbol(checkType(param.getChild(0), true), param.get("paramName")))
                    .toList();

            map.put(name, params);
        }

        return map;
    }

    private Map<String, List<Symbol>> buildLocals(JmmNode classDecl) {

        var map = new HashMap<String, List<Symbol>>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var name = method.get("funcName");
            var locals = method.getChildren(VAR_DECL).stream()
                    .map(varDecl -> new Symbol(checkType(varDecl.getChild(0), false), varDecl.get("fieldName")))
                    .toList();

            map.put(name, locals);
        }
        return map;
    }


}
