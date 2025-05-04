# Compiler Project

## Optimizations

This section describes which optimizations were performed, both on the AST and the Ollir code.

### AST Optimizations

The first moment when optimizations are done happens after the AST generation and semantic analysis and 
before the Ollir code generation. The goal is to modify the AST so that forward propagation, constant propagation 
and resolving binary expressions can take place. 



In this order, the AST was traversed, specifically assignments
and variable references, and the necessary replacements were made. This was carried out until no change was reflected 
on the tree - at this point, the phase ended.
