package absyn.semantics;

import absyn.*;
import java.util.ArrayList;
import java.util.HashMap;

public class SemanticAnalyzer implements AbsynVisitor {

  HashMap<String, ArrayList<NodeType>> table = new HashMap<>();
  public static boolean hasError = false;
  private FunctionDec currentFunction = null;
  private boolean showTable = false;
  private boolean errorPass = true;
  private boolean foundMain = false;

  public void setShowTable(boolean show) {
    this.showTable = show;
  }

 // ---------Hashmap Helper Functions---------
  private void printTable() {
    System.out.println("\n===== SYMBOL TABLE =====");
    for (String key : table.keySet()) {
        ArrayList<NodeType> list = table.get(key);
        System.out.print("  " + key + ": [");
        for (int i = 0; i < list.size(); i++) {
            NodeType node = list.get(i);
            String defType;
            if (node.def instanceof SimpleDec) defType = "Simple";
            else if (node.def instanceof ArrayDec) defType = "Array";
            else if (node.def instanceof FunctionDec) defType = "Func";
            else defType = "?";
            System.out.print("(level=" + node.level + ", type=" + defType + ", name=" + key + ")");
            if (i < list.size() - 1) System.out.print(", ");
        }
        System.out.println("]");
    }
    System.out.println("========================\n");
  }

 // inserts an entry into the hashmap
  private void insert(String name, Dec def, int level) {
    ArrayList<NodeType> list = table.get(name);
    if (list == null) { 
        list = new ArrayList<>(); 
        table.put(name, list); 
    }

    // Check for duplicate in the same scope
    if (!list.isEmpty() && list.get(0).level == level) {
        // Allow a prototype to be replaced by its full definition
        if (list.get(0).def instanceof FunctionDec && def instanceof FunctionDec) {
            FunctionDec existing = (FunctionDec) list.get(0).def;
            FunctionDec incoming = (FunctionDec) def;
            if (existing.body instanceof NilExp && !(incoming.body instanceof NilExp)) {
                list.set(0, new NodeType(name, def, level));
                return;
            }
        }
        error(def.row, def.col, "variable '" + name + "' is already declared in this scope");
        return;
    }

    list.add(0, new NodeType(name, def, level));
  }

  // looks for a given entry in the hashmap by name
  private NodeType lookup(String name) {
    ArrayList<NodeType> list = table.get(name);
    if (list != null && !list.isEmpty()) return list.get(0);
    return null;
  }

  // deletes an entry from the hashmap
  private void delete(int level) {
    ArrayList<String> toRemove = new ArrayList<>();
    for (String key : table.keySet()) {
      ArrayList<NodeType> list = table.get(key);
      while (!list.isEmpty() && list.get(0).level == level) list.remove(0);
      if (list.isEmpty()) toRemove.add(key);
    }
    for (String key : toRemove) table.remove(key);
  }

 // helper to indent during printing
  private void indent(int level) { for (int i = 0; i < level; i++) System.out.print("  "); }

  // Print all symbols at a given level before deleting them
  private void printSymbolsAtLevel(int level) {
      for (String key : table.keySet()) {
        if (!key.equals("output") && !key.equals("input")) {
          ArrayList<NodeType> list = table.get(key);
          if (!list.isEmpty() && list.get(0).level == level) {
              NodeType node = list.get(0);
              Dec def = node.def;
              
              indent(level + 1);
              if (def instanceof SimpleDec) {
                  SimpleDec sd = (SimpleDec) def;
                  System.out.println(sd.name + ": " + typeName(getType(sd)));
              } else if (def instanceof ArrayDec) {
                  ArrayDec ad = (ArrayDec) def;
                  System.out.println(ad.name + "[" + ad.size + "]: " + typeName(getType(ad)));
              } else if (def instanceof FunctionDec) {
                  System.out.println(formatFunctionSignature((FunctionDec) def));
              }
          }
        }
      }
  }

  // helper for printing errors
  private void error(int row, int col, String msg) {
    if (errorPass) {
        System.err.println("Error in line " + (row+1) + ", column " + (col+1) + ": " + msg);
        hasError = true;
    }
  }

  // helper for printing function calls
  private String formatFunctionSignature(FunctionDec funcDec) {
    StringBuilder sb = new StringBuilder();
    sb.append(funcDec.func).append(":").append(" (");
    VarDecList params = funcDec.params;
    if (params == null) {
      sb.append("void");
    } else {
      while (params != null) {
        sb.append(typeName(getType(params.head)));
        params = params.tail;
        if (params != null) sb.append(", ");
      }
    }
    
    sb.append(") -> ").append(typeName(getType(funcDec)));
    
    return sb.toString();
  }

  // helper to check type
  private int getType(Dec dec) {
    if (dec instanceof SimpleDec)
      return ((SimpleDec)dec).typ.typ;

    if (dec instanceof ArrayDec)
      return ((ArrayDec)dec).typ.typ;

    if (dec instanceof FunctionDec)
      return ((FunctionDec)dec).result.typ;

    return NameTy.VOID;
  }

  // gets type name for printing
  private String typeName(int type) {
    if (type == NameTy.INT) return "int";
    if (type == NameTy.BOOL) return "bool";
    if (type == NameTy.VOID) return "void";
    return "unknown";
  }

  // main entry point for the semantic analyzer 
  public void analyze(DecList program, int level, boolean show) {
    hasError = false;
    foundMain = false;

    this.showTable = show;
    errorPass = true; // always allow errors

    // add built-in functions
    FunctionDec inputDec = new FunctionDec(0,0,new NameTy(0,0,NameTy.INT),"input",
        null,new NilExp(0,0));
    FunctionDec outputDec = new FunctionDec(0,0,new NameTy(0,0,NameTy.VOID),"output",
        new VarDecList(0,0,new SimpleDec(0,0,new NameTy(0,0,NameTy.INT),"x"),null),
        new NilExp(0,0));
    insert("input", inputDec, level);
    insert("output", outputDec, level);

    if (showTable) {
        System.out.println("Entering the global scope:");
    }

    if (program != null)
        program.accept(this, level, false);

    if (!foundMain) {
        System.err.println("Error: program must contain a main function");
        hasError = true;
    }

    if (showTable) {
        printSymbolsAtLevel(level);
        System.out.println("Leaving the global scope");
    }

    delete(level);
  }

  // lists
  public void visit(DecList list, int level, boolean isAddr) {
    for (DecList curr = list; curr != null; curr = curr.tail) {
      if (curr.head != null) {

        // if found main is true 
        if (foundMain && curr.head instanceof FunctionDec) {
          FunctionDec funcDec = (FunctionDec) curr.head;
          error(funcDec.row, funcDec.col, "main function must be the last function in the file");
        }

        curr.head.accept(this, level, false);
      }
    }
  }

  public void visit(VarDecList list, int level, boolean isAddr) {
    for (VarDecList curr = list; curr != null; curr = curr.tail) {
      if (curr.head != null) {
        curr.head.accept(this, level, false);
      }
    }
  }

  public void visit(ExpList list, int level, boolean isAddr) {
    for (ExpList curr = list; curr != null; curr = curr.tail) {
      if (curr.head != null) {
        curr.head.accept(this, level, false);
      }
    }
  }

  //types
  public void visit(NameTy type, int level, boolean isAddr) {}

  //variables
  public void visit(SimpleVar var, int level, boolean isAddr) {
    if (lookup(var.name) == null) {
      error(var.row, var.col, "undefined variable '" + var.name + "'");
    }
  }
  public void visit(IndexVar var, int level, boolean isAddr) {
    if (var.index != null) {
        var.index.accept(this, level + 1, false);

        // check type of the index
        int indexType = getType(var.index.dtype);
        if (indexType != NameTy.INT) {
            error(var.index.row, var.index.col,
                  "array index must be of type int, got " + typeName(indexType));
        }
    }

    NodeType varType = lookup(var.name);
    if (varType == null) {
        error(var.row, var.col, "undefined variable '" + var.name + "'");
    } else if (!(varType.def instanceof ArrayDec)) {
        error(var.row, var.col, "'" + var.name + "' is not an array");
    }
  }

  // expressions
  public void visit(NilExp exp, int level, boolean isAddr) {
    exp.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.VOID),"");
  }

  public void visit(IntExp exp, int level, boolean isAddr) {
    exp.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.INT), "");
  }

  public void visit(BoolExp exp, int level, boolean isAddr) {
    exp.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.BOOL), "");
  }
  
  // variable expression visitor
  public void visit(VarExp exp, int level, boolean isAddr) {
    if (exp.variable != null)
        exp.variable.accept(this, level + 1, false);

    if (exp.variable instanceof SimpleVar) {
        NodeType expVarType = lookup(((SimpleVar)exp.variable).name);

        if (expVarType != null) {
            exp.dtype = expVarType.def;
        } else {
            // fallback inference
            if (currentFunction != null && getType(currentFunction) == NameTy.VOID)
                exp.dtype = new SimpleDec(0,0,new NameTy(0,0,NameTy.VOID),"");
            else
                exp.dtype = new SimpleDec(0,0,new NameTy(0,0,NameTy.INT),"");
        }
    }

    else if (exp.variable instanceof IndexVar) {
        NodeType expVarType = lookup(((IndexVar)exp.variable).name);

        if (expVarType != null && expVarType.def instanceof ArrayDec) {
            exp.dtype = new SimpleDec(
                0,0,
                new NameTy(0,0,((ArrayDec)expVarType.def).typ.typ),
                ""
            );
        } else if (expVarType != null) {
            exp.dtype = expVarType.def;
        } else {
            exp.dtype = new SimpleDec(0,0,new NameTy(0,0,NameTy.INT),"");
        }
    }
  }

  // call expression visitor
  public void visit(CallExp exp, int level, boolean isAddr) {
    if (exp.args != null)
        exp.args.accept(this, level + 1, false);

    NodeType funcType = lookup(exp.func);

    if (funcType == null || !(funcType.def instanceof FunctionDec)) {
        error(exp.row, exp.col, "undefined function '" + exp.func + "'");

        // fallback type inference
        if (currentFunction != null)
            exp.dtype = new SimpleDec(0,0,
                new NameTy(0,0,getType(currentFunction)), "");
        else
            exp.dtype = new SimpleDec(0,0,
                new NameTy(0,0,NameTy.INT), "");

        return;
    }

    FunctionDec fDec = (FunctionDec) funcType.def;

    // count expected vs actual args
    int expectedCount = 0;
    int actualCount = 0;
    VarDecList countParams = fDec.params;
    ExpList countArgs = exp.args;
    while (countParams != null) { expectedCount++; countParams = countParams.tail; }
    while (countArgs != null)   { actualCount++;   countArgs = countArgs.tail; }

    if (expectedCount != actualCount) {
        error(exp.row, exp.col, "incorrect number of arguments in call to '" + exp.func 
            + "', expected " + expectedCount + ", got " + actualCount);
        exp.dtype = fDec;
        return;
    }

    // type check arguments
    VarDecList params = fDec.params;
    ExpList args = exp.args;
    int argNum = 1;

    while (params != null && args != null) {
        int paramType = getType(params.head);
        int argType = getType(args.head.dtype);

        if (paramType != argType) {
            error(args.head.row, args.head.col,
                "type mismatch in argument " + argNum + " of '" + exp.func 
                + "': expected '" + typeName(paramType) + "', got '" + typeName(argType) + "'");
        }

        params = params.tail;
        args = args.tail;
        argNum++;
    }

    exp.dtype = fDec;
  }

  // op expression visitor
  public void visit(OpExp exp, int level, boolean isAddr) {
    if (exp.left != null) exp.left.accept(this, level+1, false);
    if (exp.right != null) exp.right.accept(this, level+1, false);

    int leftType = (exp.left != null) ? getType(exp.left.dtype) : NameTy.VOID;
    int rightType = (exp.right != null) ? getType(exp.right.dtype) : NameTy.VOID;

    switch (exp.op) {
      case OpExp.PLUS: case OpExp.MINUS: case OpExp.MUL: case OpExp.DIV: case OpExp.UMINUS:
        if ((exp.left != null && leftType != NameTy.INT) ||
            (exp.right != null && rightType != NameTy.INT)) {
            error(exp.row, exp.col, "arithmetic operators require int operands, got '"
            + typeName(leftType) + "' and '" + typeName(rightType) + "'");
        }
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.INT), "");
        break;

      case OpExp.LT: case OpExp.LE: case OpExp.GT: case OpExp.GE:
      case OpExp.EQ: case OpExp.NE: case OpExp.AND: case OpExp.OR:
        if ((exp.left != null && leftType != NameTy.INT && leftType != NameTy.BOOL) ||
            (exp.right != null && rightType != NameTy.INT && rightType != NameTy.BOOL)) {
            error(exp.row, exp.col, "operator requires int or bool operands, got '"
            + typeName(leftType) + "' and '" + typeName(rightType) + "'");
        }
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.BOOL), "");
        break;

      case OpExp.NOT:
        if (leftType != NameTy.BOOL) {
            error(exp.right.row, exp.right.col, "operator '!' requires a bool operand, got '"
            + typeName(rightType) + "'");
        }
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.BOOL), "");
        break;

      default:
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.INT), "");
    }
  }

  // assignment expression visitor
  public void visit(AssignExp exp, int level, boolean isAddr) {
    exp.lhs.accept(this, level, true);
    exp.rhs.accept(this, level, false);

    // stop if lhs variable is undefined
    if (exp.lhs instanceof VarExp) {
        VarExp var = (VarExp)exp.lhs;
        if (var.variable instanceof SimpleVar) {
            if (lookup(((SimpleVar)var.variable).name) == null)
                return;
        }
    }

    // stop if rhs variable is undefined
    if (exp.rhs instanceof VarExp) {
        VarExp var = (VarExp)exp.rhs;
        if (var.variable instanceof SimpleVar) {
            if (lookup(((SimpleVar)var.variable).name) == null)
                return;
        }
    }

    int lhsType = getType(exp.lhs.dtype);
    int rhsType = getType(exp.rhs.dtype);

    if (lhsType == NameTy.VOID) {
        error(exp.lhs.row, exp.lhs.col, "cannot assign to a void variable");
        return;
    }

    if (rhsType == NameTy.VOID) {
        error(exp.rhs.row, exp.rhs.col, "cannot assign a 'void' value to '" + typeName(lhsType) + "' variable");
        return;
    }

    if (lhsType != rhsType) {
        error(exp.row, exp.col, "type mismatch in assignment, cannot assign '" 
            + typeName(rhsType) + "' to '" + typeName(lhsType) + "'");
    }

    exp.dtype = exp.lhs.dtype;
  }

  // if expression visitor
  public void visit(IfExp exp, int level, boolean isAddr) {
    // level++;
    if (showTable) { indent(level + 1); System.out.println("Entering a new IF block:"); }
    if (exp.e != null) {
      exp.e.accept(this, level+1, false);
      int condType = getType(exp.e.dtype);
      if (condType != NameTy.BOOL && condType != NameTy.INT) {
          error(exp.e.row, exp.e.col, "if condition must be bool or int, got '" 
        + typeName(condType) + "'");
      }
    }
    if (exp.thenpart != null) exp.thenpart.accept(this, level+1, false);
    if (exp.elsepart != null) exp.elsepart.accept(this, level+1, false);
    exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
    if (showTable) {
      printSymbolsAtLevel(level+1);
      indent(level+1);
      System.out.println("Leaving the IF block");
    }
    delete(level + 1);
  }

  // while expression visitor
  public void visit(WhileExp exp, int level, boolean isAddr) {
    if (showTable) { indent(level + 1); System.out.println("Entering a new WHILE block:"); }
    if (exp.e != null) {
        exp.e.accept(this, level+1, false);
        int condType = getType(exp.e.dtype);
        if (condType != NameTy.BOOL && condType != NameTy.INT) {
            error(exp.e.row, exp.e.col, "while condition must be bool or int, got '"
                + typeName(condType) + "'");
        }
    }
    if (exp.body != null) exp.body.accept(this, level+1, false);
    exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
    if (showTable) {
        printSymbolsAtLevel(level + 1);
        indent(level+1);
        System.out.println("Leaving the WHILE block");
    }
    delete(level+1);
  }

  // return expression visitor
  public void visit(ReturnExp exp, int level, boolean isAddr) {
    if (exp.exp != null)
        exp.exp.accept(this, level, false);

    if (currentFunction != null) {
        int expected = getType(currentFunction);

        if (exp.exp == null || exp.exp instanceof NilExp) {
            if (expected != NameTy.VOID)
                error(exp.row, exp.col, "missing return value in non-void function '" 
                    + currentFunction.func + "': expected '" + typeName(expected) + "'");
        } else {
            int actual = getType(exp.exp.dtype);
            if (expected == NameTy.VOID)
                error(exp.row, exp.col, "void function '" + currentFunction.func 
                    + "' should not return a value, got '" + typeName(actual) + "'");
            else if (expected != actual)
                error(exp.row, exp.col, "return type mismatch in function '" + currentFunction.func 
                    + "': expected '" + typeName(expected) + "', got '" + typeName(actual) + "'");
        }
    }
  }

  // compound expression visitor
  public void visit(CompoundExp exp, int level, boolean isAddr) {
    if (showTable) {
      indent(level + 1);
      System.out.println("Entering compound expression scope:");
    }
    if (exp.decs != null) exp.decs.accept(this, level + 1, false);
    if (exp.exps != null) exp.exps.accept(this, level + 1, false);
    if (showTable) {
      printSymbolsAtLevel(level + 1);
    }
    delete(level + 1);
    exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
    if (showTable) {
      indent(level + 1);
      System.out.println("Leaving compound expression scope");
    }
  }

  // function dec visitor
  public void visit(FunctionDec funcDec, int level, boolean isAddr) {

    if (funcDec.func.equals("main")) {
        foundMain = true;
    }

    insert(funcDec.func, funcDec, level);

    if (funcDec.body instanceof NilExp) return;
    if (showTable) {
        indent(level + 1);
        System.out.println("Entering scope for function " + funcDec.func + ":");
    }

    if (funcDec.params != null)
        for (VarDecList decList = funcDec.params; decList != null; decList = decList.tail)
            if (decList.head != null)
                decList.head.accept(this, level + 1, false);

    FunctionDec prevFunc = currentFunction;
    currentFunction = funcDec;

    if (funcDec.body instanceof CompoundExp) {
        CompoundExp body = (CompoundExp) funcDec.body;

        if (body.decs != null) body.decs.accept(this, level + 1, false);
        if (body.exps != null) body.exps.accept(this, level + 1, false);

    } else {
        funcDec.body.accept(this, level + 1, false);
    }

    currentFunction = prevFunc;

    if (showTable) {
      printSymbolsAtLevel(level + 1);
      indent(level + 1);
      System.out.println("Leaving scope for function " + funcDec.func);
    }
    delete(level + 1);
  }

  // simple declaration visitor
  public void visit(SimpleDec dec, int level, boolean isAddr) {
    if (dec.typ.typ == NameTy.VOID) {
      error(dec.row, dec.col, "variable '" + dec.name + "' cannot be void");
      dec.typ = new NameTy(dec.row, dec.col, NameTy.INT);
    }
    insert(dec.name, dec, level);
  }

  // array declaration visitor
  public void visit(ArrayDec dec, int level, boolean isAddr) {
    if (dec.typ.typ == NameTy.VOID) {
      error(dec.row, dec.col, "array '" + dec.name + "' cannot be void");
      dec.typ = new NameTy(dec.row, dec.col, NameTy.INT);
    }
    insert(dec.name, dec, level);
  }
}
