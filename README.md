# Compiler Project
(other sections will be included later on)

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