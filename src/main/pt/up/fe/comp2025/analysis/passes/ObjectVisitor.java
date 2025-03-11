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

import java.util.List;
import java.util.Objects;

import static pt.up.fe.comp2025.ast.TypeUtils.*;

public class ObjectVisitor extends AnalysisVisitor {
    private String currentClass;
    private String currentSuperClass;

    @Override
    protected void buildVisitor() {
        addVisit(Kind.CLASS_DECL, this::getClassName);
        //addVisit(Kind.VAR_DECL, this::checkVarDecl);
        //addVisit(Kind.ASSIGN_STMT, this::checkAssignment);
    }

    private Void getClassName(JmmNode classNode, SymbolTable symbolTable) {
        currentClass = symbolTable.getClassName();
        currentSuperClass = symbolTable.getSuper();
        return null;
    }

    private Void checkVarDecl(JmmNode varDeclNode, SymbolTable symbolTable) {
        Type varType = getType(varDeclNode.getChild(0));

        if (Objects.equals(varDeclNode.getKind(), "UserDefinedType")) { // checks to see if user defined type is an existing object
            if (!Objects.equals(varType.getName(), currentClass) && !Objects.equals(varType.getName(), currentSuperClass)) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        varDeclNode,
                        "Type doesn't exist: " + varType.getName()
                ));
            }
        }

        return null;
    }

    private Void checkAssignment(JmmNode assignmentNode, SymbolTable symbolTable) {
        String assignmentKind = assignmentNode.getChild(0).getKind();

        if (Objects.equals(assignmentKind, "NewObject")) {
            String obj = assignmentNode.getChild(0).get("className");
            if (!Objects.equals(obj, currentClass) && !Objects.equals(obj, currentSuperClass)) {
                addReport(ReportUtils.buildErrorReport(
                        Stage.SEMANTIC,
                        assignmentNode,
                        "New object instantiation failed because object doesn't exist: " + obj
                ));
            }
        }
        return null;
    }


}
