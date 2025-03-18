package pt.up.fe.comp2025.symboltable;

import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Type;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2025.ast.Kind;
import pt.up.fe.comp2025.ast.TypeUtils;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.*;

import static pt.up.fe.comp2025.ast.Kind.*;

public class JmmSymbolTableBuilder {

    // In case we want to already check for some semantic errors during symbol table building.
    private List<Report> reports;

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
        var imports = buildImports(root);
        var classDecl = root.getChildren(CLASS_DECL).getFirst(); // assuming one class

        //SpecsCheck.checkArgument(Kind.CLASS_DECL.check(classDecl), () -> "Expected a class declaration: " + classDecl);
        String className = classDecl.get("className");
        String superClassName = getSuperClassName(classDecl); // separate function to handle possible superClass non-existence

        var fields = buildFields(classDecl);
        var methods = buildMethods(classDecl);
        var returnTypes = buildReturnTypes(classDecl, className);
        var params = buildParams(classDecl);
        var locals = buildLocals(classDecl);

        return new JmmSymbolTable(className, superClassName, imports, fields, methods, returnTypes, params, locals);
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
            System.out.println("[ERROR] " + e.getMessage());
        }
        return superClassName;
    }

    private List<Symbol> buildFields(JmmNode classDecl) {
        List<Symbol> fields = new ArrayList<>();
        for (var field : classDecl.getChildren(VAR_DECL)) {
            String fieldName = field.get("fieldName");
            Type fieldType = TypeUtils.getType(field.getChild(0));

            //Ensure correct handling of user-defined types
            if (field.getChild(0).getKind().equals("UserDefinedType")) {
                fieldType = new Type(field.getChild(0).get("baseType"), false);
            }

            fields.add(new Symbol(fieldType, fieldName));
        }
        return fields;
    }



    private List<String> buildMethods(JmmNode classDecl) {
        List<String> methods = new ArrayList<>();
        for (var method : classDecl.getChildren(METHOD_DECL)) {
            String methodName = method.get("funcName");

            //Include main() since it's a valid method
            methods.add(methodName);
        }
        return methods;
    }



    private Map<String, Type> buildReturnTypes(JmmNode classDecl, String className) {
        Map<String, Type> map = new HashMap<>();

        for (var method : classDecl.getChildren(METHOD_DECL)) {
            var funcName = method.get("funcName");
            Type returnType;
            List<JmmNode> children = method.getChildren();
            Set<String> typeKinds = Set.of("Type", "VarArgsType", "BooleanType", "ArrayType", "UserDefinedType");

            if (!children.isEmpty() && typeKinds.contains(children.getFirst().getKind())) {
                returnType = TypeUtils.getType(children.getFirst());

                //Ensure user-defined return types (like MethodsAndFields) are handled properly
                if (returnType.getName().equals(className)) {
                    returnType = new Type(className, false);
                }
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
                    .map(param -> {
                        Type type = TypeUtils.getType(param.getChild(0));
                        boolean isVarArgs = param.getChild(0).getKind().equals("VarArgsType");

                        //Ensure user-defined types are correctly stored
                        if (param.getChild(0).getKind().equals("UserDefinedType")) {
                            type = new Type(param.getChild(0).get("baseType"), false);
                        }

                        return new Symbol(new Type(type.getName(), isVarArgs || type.isArray()), param.get("paramName"));
                    })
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
                    .map(varDecl -> new Symbol(TypeUtils.getType(varDecl.getChild(0)), varDecl.get("fieldName")))
                    .toList();

            map.put(name, locals);
        }
        return map;
    }


}
