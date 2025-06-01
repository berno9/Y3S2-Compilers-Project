grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

CLASS : 'class' ;
INT : 'int' ;
PUBLIC : 'public' ;
RETURN : 'return' ;
IF : 'if';
ELSE : 'else';
WHILE : 'while';

WS : [ \t\n\r\f]+ -> skip ;
SPECIALS : '_' | '$';
ID : ([a-zA-Z] | SPECIALS) ([a-zA-Z0-9] | SPECIALS)* ;
INTEGER : '0' | [1-9] [0-9]* ;
COMMENT : '//' ~[\r\n]* -> skip ;
MULTILINECOMMENT : '/*' .*? '*/' -> skip ;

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
    : (PUBLIC {$isPublic=true;})? type funcName=ID '(' ( param ( ',' param )* )? ')' '{' ( varDecl)* ( stmt )* returnStmt ';' '}' #OtherMethod
    | (PUBLIC {$isPublic=true;})? 'static' mainType funcName=ID '(' 'String' '[' ']' paramName=ID ')' '{' ( varDecl)* ( stmt )* '}' #MainMethod
    ;
returnStmt : 'return' returnExpr=expr;

param : type paramName=ID;

mainType : baseType='void' ;

type locals[boolean isArray=false, boolean isVarArgs=false]
    : baseType='int' ('...' {$isVarArgs=true;})? #VarArgsType
    | baseType='boolean' #BooleanType
    | baseType='int' ('['']' {$isArray=true;})? #ArrayType
    | baseType='String'  #StringType
    | baseType=ID #UserDefinedType
    ;

stmt
    : '{' stmt* '}'                         #BlockStmt
    | IF '(' condition=expr ')' thenStmt=stmt ELSE elseStmt=stmt  #IfElseStmt
    | WHILE '(' condition=expr ')' body=stmt         #WhileStmt
    | expr ';'                                         #ExpressionStmt
    | ';' #EmptyStmt
    | variable=ID '=' value=expr ';'                   #AssignStmt
    | array=ID '[' index=expr ']' '=' value=expr ';'   #ArrayAssign
    ;


expr
    : array=expr '[' index=expr ']'               #ArrayAccess
    | array=expr '.' method=ID                     #ArrayLength
    | object=expr '.' method=ID '(' (expr ( ',' expr )* )? ')'  #MethodCall
    | 'new' 'int' '[' size=expr ']'               #NewIntArray
    | 'new' name=ID '(' ')'                       #NewObject
    | '(' inner=expr ')'                          #ParenthesizedExpr
    | '[' (expr (',' expr)*)? ']'                 #ArrayInitializer
    | op='!' expr                                 #Negation
    | left=expr op=( '*' | '/' ) right=expr       #BinaryExpr
    | left=expr op=('+' | '-') right=expr         #BinaryExpr
    | left=expr op=('<' | '>') right=expr         #BinaryExpr
    | left=expr op='&&' right=expr                #BinaryExpr
    | left=expr op='||' right=expr                #BinaryExpr
    | name=INTEGER                               #IntegerLiteral
    | name='true'                                      #Boolean
    | name='false'                                     #Boolean
    | name=ID                                     #VarRefExpr
    | name='this'                                      #ThisExpr
    ;





