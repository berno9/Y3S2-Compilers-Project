grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

CLASS : 'class' ;
INT : 'int' ;
PUBLIC : 'public' ;
RETURN : 'return' ;

WS : [ \t\n\r\f]+ -> skip ;
SPECIALS : '_' | '$';
ID : ([a-zA-Z] | SPECIALS) ([a-zA-Z0-9] | SPECIALS)* ;
INTEGER : '0' | [1-9] [0-9]* ;
COMMENT : '//' ~[\r\n]* -> skip ;

program : (importDecl)* classDecl EOF ;

importDecl : 'import' importName ( '.' importName)* ';' ;

importName : value=ID;

classDecl
  : 'class' className=ID superClassDecl? '{' ( varDecl )* ( methodDecl )* '}'
  ;

superClassDecl
  : 'extends' superClassName=ID
  ;

varDecl : type fieldName=ID ';' ;

methodDecl locals[boolean isPublic=false]
    : (PUBLIC {$isPublic=true;})? type funcName=ID '(' ( param ( ',' param )* )? ')' '{' ( varDecl)* ( stmt )* 'return' expr ';' '}'
    | (PUBLIC {$isPublic=true;})? 'static' 'void' funcName='main' '(' 'String' '[' ']' ID ')' '{' ( varDecl)* ( stmt )* '}'
    ;

param : type paramName=ID;

type locals[boolean isArray=false, boolean isVarArgs=false]
    : baseType='int' ('...' {$isVarArgs=true;})? #VarArgsType
    | baseType='boolean' #BooleanType
    | baseType='int' ('['']' {$isArray=true;})? #ArrayType
    | baseType='String'  #StringType
    | baseType=ID #UserDefinedType
    ;

stmt
    : '{' stmt* '}'                         #BlockStmt
    | 'if' '(' condition=expr ')' thenStmt=stmt 'else' elseStmt=stmt  #IfElseStmt // TypeCheckVisitor
    | 'while' '(' condition=expr ')' body=stmt         #WhileStmt                // TypeCheckVisitor
    | expr ';'                                         #ExpressionStmt
    | variable=ID '=' value=expr ';'                   #AssignStmt    // TypeCheckVisitor
    | array=ID '[' index=expr ']' '=' value=expr ';'   #ArrayAssign
    ;


expr
    : op='!' expr                                 #Negation // TypeCheckVisitor
    | left=expr op=( '*' | '/' ) right=expr       #BinaryExpr // TypeCheckVisitor
    | left=expr op=('+' | '-') right=expr         #BinaryExpr // TypeCheckVisitor
    | left=expr op=('<' | '>') right=expr         #BinaryExpr // TypeCheckVisitor
    | left=expr op='&&' right=expr                #BinaryExpr // TypeCheckVisitor
    | left=expr op='||' right=expr                #BinaryExpr // TypeCheckVisitor
    | array=expr '[' index=expr ']'               #ArrayAccess // TypeCheckVisitor
    | array=expr '.' 'length'                     #ArrayLength
    | object=expr '.' method=ID '(' (param ( ',' param )* )? ')'  #MethodCall
    | 'new' 'int' '[' size=expr ']'               #NewIntArray  // TypeCheckVisitor
    | 'new' name=ID '(' ')'                       #NewObject
    | '(' inner=expr ')'                          #ParenthesizedExpr
    | '[' (expr (',' expr)*)? ']'                 #ArrayInitializer // TypeCheckVisitor
    | value=INTEGER                               #IntegerLiteral  // TypeCheckVisitor
    | 'true'                                      #Boolean
    | 'false'                                     #Boolean
    | name=ID                                     #VarRefExpr  // TypeCheckVisitor
    | 'this'                                      #ThisExpr
    ;





