package absyn.semantics;

import absyn.*;
import java.util.ArrayList;
import java.util.HashMap;

public class SemanticAnalyzer implements AbsynVisitor {

  HashMap<String, ArrayList<NodeType>> table = new HashMap<>();
  HashMap<Integer, ArrayList<String>> pendingSymbols = new HashMap<>();
  public static boolean hasError = false;
  private FunctionDec currentFunction = null;
  private boolean showTable = false;
  private boolean errorPass = true;
  private boolean foundMain = false;

  public void setShowTable(boolean show) {
    this.showTable = show;
  }

 // ---------Hashmap Helper Functions---------

 // inserts an entry into the hashmap
  private void insert(String name, Dec def, int level) {
    ArrayList<NodeType> list = table.get(name);
    if (list == null) { 
        list = new ArrayList<>(); 
        table.put(name, list); 
    }

    // Check for duplicate in the same scope
    if (!list.isEmpty() && list.get(0).level == level) {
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

  // collect a symbol string to be printed at scope exit
  private void collectSymbol(int level, String str) {
    pendingSymbols.computeIfAbsent(level, k -> new ArrayList<>()).add(str);
  }

  // flush all collected symbols for a scope level (prints and removes them)
  private void flushSymbols(int level) {
    ArrayList<String> syms = pendingSymbols.remove(level);
    if (syms == null) return;
    for (String s : syms) { indent(level); System.out.println(s); }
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
    sb.append(funcDec.func).append(": ").append(typeName(getType(funcDec))).append(" (");
    VarDecList params = funcDec.params;
    while (params != null) {
        sb.append(typeName(getType(params.head)));
        params = params.tail;
        if (params != null) sb.append(", ");
    }
    sb.append(")");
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
        collectSymbol(level, formatFunctionSignature(inputDec));
        collectSymbol(level, formatFunctionSignature(outputDec));
    }

    if (showTable) {
        indent(level);
        System.out.println("Entering the global scope:");
    }

    if (program != null)
        program.accept(this, level);

    if (!foundMain) {
        System.err.println("Error: program must contain a main function");
        hasError = true;
    }

    if (showTable) {
        flushSymbols(level);
        indent(level);
        System.out.println("Leaving the global scope");
    }

    delete(level);
  }

  // lists
  public void visit(DecList list, int level) {
    for (DecList curr = list; curr != null; curr = curr.tail) {
      if (curr.head != null) {

        // if found main is true 
        if (foundMain && curr.head instanceof FunctionDec) {
          FunctionDec funcDec = (FunctionDec) curr.head;
          error(funcDec.row, funcDec.col, "main function must be the last function in the file");
        }

        curr.head.accept(this, level);
      }
    }
  }

  public void visit(VarDecList list, int level) {
    for (VarDecList curr = list; curr != null; curr = curr.tail) {
      if (curr.head != null) {
        curr.head.accept(this, level);
      }
    }
  }

  public void visit(ExpList list, int level) {
    for (ExpList curr = list; curr != null; curr = curr.tail) {
      if (curr.head != null) {
        curr.head.accept(this, level);
      }
    }
  }

  //types
  public void visit(NameTy type, int level) {}

  //variables
  public void visit(SimpleVar var, int level) {
    if (lookup(var.name) == null) {
      error(var.row, var.col, "Undefined variable '" + var.name + "'");
    }
  }
  public void visit(IndexVar var, int level) {
    if (var.index != null) {
        var.index.accept(this, level + 1);

        // check type of the index
        int indexType = getType(var.index.dtype);
        if (indexType != NameTy.INT) {
            error(var.index.row, var.index.col,
                  "Array index must be of type int, got " + typeName(indexType));
        }
    }

    NodeType varType = lookup(var.name);
    if (varType == null) {
        error(var.row, var.col, "Undefined variable '" + var.name + "'");
    } else if (!(varType.def instanceof ArrayDec)) {
        error(var.row, var.col, "'" + var.name + "' is not an array");
    }
  }

  // expressions
  public void visit(NilExp exp, int level) {
    exp.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.VOID),"");
  }

  public void visit(IntExp exp, int level) {
    exp.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.INT), "");
  }

  public void visit(BoolExp exp, int level) {
    exp.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.BOOL), "");
  }
  
  // variable expression visitor
  public void visit(VarExp exp, int level) {
    if (exp.variable != null)
        exp.variable.accept(this, level + 1);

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
  public void visit(CallExp exp, int level) {
    if (exp.args != null)
        exp.args.accept(this, level + 1);

    NodeType funcType = lookup(exp.func);

    if (funcType == null || !(funcType.def instanceof FunctionDec)) {
      error(exp.row, exp.col, "Undefined function '" + exp.func + "'");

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

    // type check arguments
    VarDecList params = fDec.params;
    ExpList args = exp.args;

    while (params != null && args != null) {
        Dec paramDec = params.head;
        Exp argExp = args.head;

        int paramType = getType(paramDec);
        int argType = getType(argExp.dtype);

        if (paramType != argType) {
            error(argExp.row, argExp.col,
                  "Type mismatch in argument for function '" + exp.func + "'");
        }

        params = params.tail;
        args = args.tail;
    }

    if (params != null || args != null) {
        error(exp.row, exp.col,
              "Incorrect number of arguments in call to '" + exp.func + "'");
    }

    exp.dtype = fDec;
  }

  // op expression visitor
  public void visit(OpExp exp, int level) {
    if (exp.left != null) exp.left.accept(this, level+1);
    if (exp.right != null) exp.right.accept(this, level+1);

    int leftType = (exp.left != null) ? getType(exp.left.dtype) : NameTy.VOID;
    int rightType = (exp.right != null) ? getType(exp.right.dtype) : NameTy.VOID;

    switch (exp.op) {
      case OpExp.PLUS: case OpExp.MINUS: case OpExp.MUL: case OpExp.DIV: case OpExp.UMINUS:
        if ((exp.left != null && leftType != NameTy.INT) ||
            (exp.right != null && rightType != NameTy.INT)) {
            error(exp.row, exp.col, "Arithmetic operators require int operands");
        }
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.INT), "");
        break;

      case OpExp.LT: case OpExp.LE: case OpExp.GT: case OpExp.GE:
      case OpExp.EQ: case OpExp.NE: case OpExp.AND: case OpExp.OR:
        if ((exp.left != null && leftType != NameTy.INT && leftType != NameTy.BOOL) ||
            (exp.right != null && rightType != NameTy.INT && rightType != NameTy.BOOL)) {
            error(exp.row, exp.col, "Operator requires int or bool operands");
        }
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.BOOL), "");
        break;

      case OpExp.NOT:
        if (leftType != NameTy.BOOL) {
            error(exp.row, exp.col, "Operator '!' requires a bool operand");
        }
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.BOOL), "");
        break;

      default:
        exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.INT), "");
    }
  }

  // assignment expression visitor
  public void visit(AssignExp exp, int level) {
    exp.lhs.accept(this, level);
    exp.rhs.accept(this, level);

    // stop if lhs variable is undefined
    if (exp.lhs instanceof VarExp) {
        VarExp var = (VarExp)exp.lhs;

        if (var.variable instanceof SimpleVar) {
            if (lookup(((SimpleVar)var.variable).name) == null)
                return;
        }
    }

    int lhsType = getType(exp.lhs.dtype);
    int rhsType = getType(exp.rhs.dtype);

    if (rhsType == NameTy.VOID || lhsType == NameTy.VOID) {
        error(exp.rhs.row, exp.rhs.col, "Cannot assign a void value");
    }

    if (lhsType != rhsType) {
        error(exp.row, exp.col, "Type mismatch in assignment");
    }

    exp.dtype = exp.lhs.dtype;
  }

  // if expression visitor
  public void visit(IfExp exp, int level) {
    level++;
    if (showTable) { indent(level); System.out.println("Entering a new IF block:"); }
    if (exp.e != null) {
      exp.e.accept(this, level+1);
      int condType = getType(exp.e.dtype);
      if (condType != NameTy.BOOL && condType != NameTy.INT) {
          error(exp.e.row, exp.e.col, "If condition must be bool or int");
      }
    }
    if (exp.thenpart != null) exp.thenpart.accept(this, level+1);
    if (exp.elsepart != null) exp.elsepart.accept(this, level+1);
    exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
    if (showTable) { flushSymbols(level+1); indent(level); System.out.println("Leaving the IF block"); }
  }

  // while expression visitor
  public void visit(WhileExp exp, int level) {
    level++;
    if (showTable) { indent(level); System.out.println("Entering a new WHILE block:"); }
    if (exp.e != null) exp.e.accept(this, level+1);
    if (exp.body != null) exp.body.accept(this, level+1);
    exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
    if (showTable) { flushSymbols(level+1); indent(level); System.out.println("Leaving the WHILE block"); }
  }

  // return expression visitor
  public void visit(ReturnExp exp, int level) {
    if (exp.exp != null)
      exp.exp.accept(this, level);

    if (currentFunction != null && exp.exp != null) {
      int expected = getType(currentFunction);
      int actual = getType(exp.exp.dtype);

      if (expected != actual)
        error(exp.row, exp.col, "Return type mismatch");
    }
  }

  // compound expression visitor
  public void visit(CompoundExp exp, int level) {
    if (exp.decs != null) exp.decs.accept(this, level);
    if (exp.exps != null) exp.exps.accept(this, level);
    delete(level);
    exp.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
  }

  // function dec visitor
  public void visit(FunctionDec funcDec, int level) {

    if (funcDec.func.equals("main")) {
        foundMain = true;
    }

    if (!(funcDec.body instanceof NilExp)) {
        insert(funcDec.func, funcDec, level);
        if (showTable) collectSymbol(level, formatFunctionSignature(funcDec));
    }

    if (funcDec.body instanceof NilExp) return;

    if (showTable) {
        indent(level);
        System.out.println("Entering scope for function " + funcDec.func);
    }
    level++;

    if (funcDec.params != null)
        for (VarDecList decList = funcDec.params; decList != null; decList = decList.tail)
            if (decList.head != null)
                decList.head.accept(this, level);

    FunctionDec prevFunc = currentFunction;
    currentFunction = funcDec;

    if (funcDec.body instanceof CompoundExp) {
        CompoundExp body = (CompoundExp) funcDec.body;

        if (body.decs != null) body.decs.accept(this, level);
        if (body.exps != null) body.exps.accept(this, level);

    } else {
        funcDec.body.accept(this, level);
    }

    currentFunction = prevFunc;

    if (showTable) flushSymbols(level);
    delete(level);
    level--;
    if (showTable) {
      indent(level);
      System.out.println("Leaving scope for function " + funcDec.func);
    }
  }

  // simple declaration visitor
  public void visit(SimpleDec dec, int level) {
    if (dec.typ.typ == NameTy.VOID) {
      error(dec.row, dec.col, "Variable '" + dec.name + "' cannot be void");
      dec.typ = new NameTy(dec.row, dec.col, NameTy.INT);
    }
    insert(dec.name, dec, level);
    if (showTable) collectSymbol(level, typeName(getType(dec)) + " " + dec.name);
  }

  // array declaration visitor
  public void visit(ArrayDec dec, int level) {
    if (dec.typ.typ == NameTy.VOID) {
      error(dec.row, dec.col, "Array '" + dec.name + "' cannot be void");
      dec.typ = new NameTy(dec.row, dec.col, NameTy.INT);
    }
    insert(dec.name, dec, level);
    if (showTable) collectSymbol(level, typeName(getType(dec)) + " " + dec.name + "[" + dec.size + "]");
  }
}
