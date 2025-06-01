# Compiler Project
(other sections will be included later on)

## Semantic Analysis

Semantic Analysis is a crucial phase in the compilation process that follows syntax analysis (parsing). 
While the parser ensures that the source code conforms to the grammar of the programming language, 
semantic analysis checks for meaningful correctness according to the language's rules.

### Scope and Symbol Table Management

The Symbol Table stores all data related to names and types - methods, variables, fields, parameters, among others.
This was of tremendous help, since it facilitated type checking and comparison in several scenarios.
The following section describes what those are in more detail.

### Key Responsibilities

#### Type Checking

Ensures that operations are performed between compatible types 
(such as unary and binary expressions, array methods and accesses).

#### Return Type Alignment

Guarantees the equality between the supposed return type (the type of the expression after "return ") and the expected
method return type.

#### Statement Correctness

It was also essential to visit statements like if-else and while blocks and assignments.
The latter must have the same variable type on both sides.

#### Duplicate Prevention

Duplicate variable names within the same scopes of Javamm was not allowed.

### Output
1. A semantically validated Abstract Syntax Tree (AST), ready for Intermediate Code Generation.
2. A complete Symbol Table containing all identifiers with associated metadata.
3. A list of semantic errors, if any, with meaningful messages and source code locations to aid debugging.

## Optimizations

This section describes which optimizations were performed, both on the AST and the Ollir code.

### AST Optimizations

The first moment when optimizations are done happens after the AST generation and semantic analysis and 
before the Ollir code generation. The goal is to modify the nodes of the AST so that forward propagation, 
constant propagation and resolving binary expressions can take place. 

#### Forward Propagation

Replaces uses of variables with their most recent assigned values when safe to do so.

```java
int a = 5;
int b = a;  // ← 'a' is 5, so we can say: int b = 5;
```

This simplifies variable usage and can eliminate unnecessary assignments.

#### Constant Propagation

Replaces variables known to hold constant values with those constants throughout the program.

```java
int x = 3;
int y = x + 2;  // ← becomes: int y = 3 + 2;
```

Makes code more predictable and prepares it for constant folding (below).

#### Resolving Binary Expressions (a.k.a. Constant Folding)

Computes constant binary expressions at compile time instead of runtime.

```java
int x = 3 + 2;  // ← resolved to: int x = 5;
```

Reduces runtime computation, especially useful after constant propagation.


The term "forward folding" can also be applied here - It’s essentially constant propagation + constant folding 
done on-the-fly during AST traversal. It's called “forward” because it propagates constants forward through the 
program, simplifying as it goes.


The AST was traversed with these optimizations in mind (in the shown order), specifically assignments and variable 
references, and the necessary replacements were made. This was carried out until no change was reflected 
on the tree - at this point, the phase ended.

### Ollir Optimizations

After generating the Ollir code, it was crucial to decide which registers to assign to each variable.

#### Liveness Analysis
The purpose of this stage was to determine when each variable is “live” (i.e., needed later) 
at each point in the program. A variable is live at a program point if its value may be used in the future.
This stage returned a mapping of live-in and live-out sets per instruction.

```
a := 5;
b := a + 1; // ← a is live here
c := b + 2; // ← b is live here
```

If a is never used again after assigning to b, it's not live after that point.

#### Interference Graph Construction

The next step was to build a graph where each node is a variable, and edges indicate overlapping lifetimes - 
if the variables interfere, they cannot share a register. An edge between A and B means A and B are live at the same time 
and can’t share a register.

#### Graph Coloring (Register Allocation)
All there was left was to assign registers to variables using the interference graph, aiming to minimize total 
register use. This was done via graph coloring: 

- Each color represents a register; 
- No two connected nodes (variables) can have the same color; 
- If you run out of colors (registers), halt execution (some variables may be spilled to memory in more complex compilers).


These steps allow for Ollir code generation that uses as few registers as possible, never reuses registers for variables 
with overlapping lifetimes and keeps code clean and optimized for backend translation.

## Jasmin Code Generation

Jasmin Code Generation is the final stage in the backend of the compiler pipeline. In this phase, the compiler 
translates the optimized OLLIR (Optimized Low-Level Intermediate Representation) code into Jasmin assembly, 
a human-readable representation of Java bytecode. Jasmin code can then be assembled into .class files using the 
Jasmin assembler, making the compiled program executable on the Java Virtual Machine (JVM).

### Objectives 

#### Lowering OLLIR to JVM-compatible Instructions

OLLIR, being a structured and simplified intermediate form, closely mirrors the JVM's stack-based execution model. 
This phase maps OLLIR constructs (like assignments, operations, method invocations, conditionals, etc.) to 
equivalent Jasmin instructions.

#### Stack Management
Because the JVM operates on a stack machine, generating correct Jasmin code requires precise stack depth tracking. 
The code generator must:

1. Push operands onto the stack before operations.
2. Pop results correctly after computations.
3. Maintain accurate .limit stack directives for each method.

#### Local Variable Handling

Jasmin uses indexed local variable slots. The code generator must allocate and track:

1. Parameter and local variable positions.
2. .limit locals for each method.

#### Control Flow Translation

Conditional and loop structures in OLLIR are translated into:

1. if_icmp*, goto, and label directives in Jasmin.
2. Correct label generation to preserve control flow integrity.

#### Method and Class Declarations

The generator produces:

1. .class and .super directives for class metadata.
2. .method declarations with proper attributes (public, static, etc.).
3. Return types and stack/locals limits per method.

## Final Considerations

This project was an overall fun project to code. The concept of a compiler has an intriguing theoretical background
and the teachers provided the students with a robust library they could set off from.

This compiler project demonstrates a complete and modular pipeline for translating a high-level Java-like language 
into executable JVM bytecode. From lexical and syntactic analysis to semantic validation, intermediate 
representation with OLLIR, optimization, and final code generation using Jasmin, each stage showcases essential 
concepts in compiler construction.
The use of OLLIR as an intermediate step not only simplifies the code generation process but also enables 
optimization opportunities before targeting the JVM. The final output is fully compatible with standard Java 
tooling, making it easy to integrate and execute.
This project reflects a deep understanding of compiler design principles and serves as a strong foundation for 
future enhancements such as:

1. Advanced optimizations (e.g., inlining, dead code elimination)

2. Support for object-oriented features (inheritance, dynamic dispatch)

3. More robust error handling and diagnostics

4. Integration with IDEs or custom runtime environments

The modular structure of the compiler makes it easily extendable for research, teaching, or 
real-world application in language tooling.