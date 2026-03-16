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
        return; // optional: skip inserting duplicate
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

  // helper for printing errors
  private void error(int row, int col, String msg) {
    if (errorPass) {
        System.err.println("Error in line " + (row+1) + ", column " + (col+1) + ": " + msg);
        hasError = true;
    }
  }

  // helper for printing function calls
  private String formatFunctionSignature(FunctionDec f) {
    StringBuilder sb = new StringBuilder();
    sb.append(f.func).append(": ").append(typeName(getType(f))).append(" (");
    VarDecList params = f.params;
    while (params != null) {
        sb.append(typeName(getType(params.head)));
        params = params.tail;
        if (params != null) sb.append(", ");
    }
    sb.append(")");
    return sb.toString();
  }

  // helper to check type
  private int getType(Dec d) {
    if (d instanceof SimpleDec)
      return ((SimpleDec)d).typ.typ;

    if (d instanceof ArrayDec)
      return ((ArrayDec)d).typ.typ;

    if (d instanceof FunctionDec)
      return ((FunctionDec)d).result.typ;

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

    // add built-in functions
    insert("input", new FunctionDec(0, 0, new NameTy(0, 0, NameTy.INT), "input", null, new NilExp(0, 0)), level);
    insert("output", new FunctionDec(0, 0, new NameTy(0, 0, NameTy.VOID), "output",
        new VarDecList(0, 0, new SimpleDec(0, 0, new NameTy(0, 0, NameTy.INT), "x"), null),
        new NilExp(0, 0)), level);

    // only check errors
    this.showTable = false;
    errorPass = true;
    if (program != null) program.accept(this, level);

    if (!foundMain) {
      System.err.println("Error: program must contain a main function");
      hasError = true;
    }

    // print the tree strucutre
    if (show) {
        this.showTable = true;
        errorPass = false; // disable error reporting
        if (showTable) { indent(level); System.out.println("Entering the global scope:"); }
        if (program != null) program.accept(this, level);
        if (showTable) { indent(level); System.out.println("Leaving the global scope"); }
    }

    delete(level);
  }

  // lists
  public void visit(DecList l, int level) {
    for (DecList c = l; c != null; c = c.tail) {
      if (c.head != null) {
        c.head.accept(this, level);
      }
    }
  }

  public void visit(VarDecList l, int level) {
    for (VarDecList c = l; c != null; c = c.tail) {
      if (c.head != null) {
        c.head.accept(this, level);
      }
    }
  }

  public void visit(ExpList l, int level) {
    for (ExpList c = l; c != null; c = c.tail) {
      if (c.head != null) {
        c.head.accept(this, level);
      }
    }
  }

  //types
  public void visit(NameTy t, int level) {}

  //variables
  public void visit(SimpleVar v, int level) {
    if (lookup(v.name) == null) {
      error(v.row, v.col, "Undefined variable '" + v.name + "'");
    }
  }
  public void visit(IndexVar v, int level) {
    if (v.index != null) {
        v.index.accept(this, level + 1);

        // check type of the index
        int indexType = getType(v.index.dtype);
        if (indexType != NameTy.INT) {
            error(v.index.row, v.index.col,
                  "Array index must be of type int, got " + typeName(indexType));
        }
    }

    NodeType nt = lookup(v.name);
    if (nt == null) {
        error(v.row, v.col, "Undefined variable '" + v.name + "'");
    } else if (!(nt.def instanceof ArrayDec)) {
        error(v.row, v.col, "'" + v.name + "' is not an array");
    }
  }

  // expressions
  public void visit(NilExp e, int level) {
    e.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.VOID),"");
  }

  public void visit(IntExp e, int level) {
    e.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.INT), "");
  }

  public void visit(BoolExp e, int level) {
    e.dtype = new SimpleDec(0, 0, new NameTy(0, 0, NameTy.BOOL), "");
  }
  
  // variable expression visitor
  public void visit(VarExp e, int level) {
    if (e.variable != null)
        e.variable.accept(this, level + 1);

    if (e.variable instanceof SimpleVar) {
        NodeType nt = lookup(((SimpleVar)e.variable).name);

        if (nt != null) {
            e.dtype = nt.def;
        } else {
            // fallback inference
            if (currentFunction != null && getType(currentFunction) == NameTy.VOID)
                e.dtype = new SimpleDec(0,0,new NameTy(0,0,NameTy.VOID),"");
            else
                e.dtype = new SimpleDec(0,0,new NameTy(0,0,NameTy.INT),"");
        }
    }

    else if (e.variable instanceof IndexVar) {
        NodeType nt = lookup(((IndexVar)e.variable).name);

        if (nt != null && nt.def instanceof ArrayDec) {
            e.dtype = new SimpleDec(
                0,0,
                new NameTy(0,0,((ArrayDec)nt.def).typ.typ),
                ""
            );
        } else if (nt != null) {
            e.dtype = nt.def;
        } else {
            e.dtype = new SimpleDec(0,0,new NameTy(0,0,NameTy.INT),"");
        }
    }
  }

  // call expression visitor
  public void visit(CallExp e, int level) {
    if (e.args != null)
        e.args.accept(this, level + 1);

    NodeType nt = lookup(e.func);

    if (nt == null || !(nt.def instanceof FunctionDec)) {
      error(e.row, e.col, "Undefined function '" + e.func + "'");

      // fallback type inference
      if (currentFunction != null)
          e.dtype = new SimpleDec(0,0,
              new NameTy(0,0,getType(currentFunction)), "");
      else
          e.dtype = new SimpleDec(0,0,
              new NameTy(0,0,NameTy.INT), "");

      return;
    }

    FunctionDec f = (FunctionDec) nt.def;

    // print the fucntion signature
    if (showTable) {
        indent(level);
        System.out.println(formatFunctionSignature(f));
    }

    // type check arguments
    VarDecList params = f.params;
    ExpList args = e.args;

    while (params != null && args != null) {
        Dec paramDec = params.head;
        Exp argExp = args.head;

        int paramType = getType(paramDec);
        int argType = getType(argExp.dtype);

        if (paramType != argType) {
            error(argExp.row, argExp.col,
                  "Type mismatch in argument for function '" + e.func + "'");
        }

        params = params.tail;
        args = args.tail;
    }

    if (params != null || args != null) {
        error(e.row, e.col,
              "Incorrect number of arguments in call to '" + e.func + "'");
    }

    e.dtype = f;
  }

  // op expression visitor
  public void visit(OpExp e, int level) {
    if (e.left != null) e.left.accept(this, level+1);
    if (e.right != null) e.right.accept(this, level+1);

    int leftType = (e.left != null) ? getType(e.left.dtype) : NameTy.VOID;
    int rightType = (e.right != null) ? getType(e.right.dtype) : NameTy.VOID;

    switch (e.op) {
      case OpExp.PLUS: case OpExp.MINUS: case OpExp.MUL: case OpExp.DIV: case OpExp.UMINUS:
        if ((e.left != null && leftType != NameTy.INT) ||
            (e.right != null && rightType != NameTy.INT)) {
            error(e.row, e.col, "Arithmetic operators require int operands");
        }
        e.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.INT), "");
        break;

      case OpExp.LT: case OpExp.LE: case OpExp.GT: case OpExp.GE:
      case OpExp.EQ: case OpExp.NE: case OpExp.AND: case OpExp.OR:
        if ((e.left != null && leftType != NameTy.INT && leftType != NameTy.BOOL) ||
            (e.right != null && rightType != NameTy.INT && rightType != NameTy.BOOL)) {
            error(e.row, e.col, "Operator requires int or bool operands");
        }
        e.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.BOOL), "");
        break;

      case OpExp.NOT:
        if (leftType != NameTy.BOOL) {
            error(e.row, e.col, "Operator '!' requires a bool operand");
        }
        e.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.BOOL), "");
        break;

      default:
        e.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.INT), "");
    }
  }

  // assignment expression visitor
  public void visit(AssignExp e, int level) {
    e.lhs.accept(this, level);
    e.rhs.accept(this, level);

    // stop if lhs variable is undefined
    if (e.lhs instanceof VarExp) {
        VarExp v = (VarExp)e.lhs;

        if (v.variable instanceof SimpleVar) {
            if (lookup(((SimpleVar)v.variable).name) == null)
                return;
        }
    }

    int lhsType = getType(e.lhs.dtype);
    int rhsType = getType(e.rhs.dtype);

    if (rhsType == NameTy.VOID || lhsType == NameTy.VOID) {
        error(e.rhs.row, e.rhs.col, "Cannot assign a void value");
    }

    if (lhsType != rhsType) {
        error(e.row, e.col, "Type mismatch in assignment");
    }

    e.dtype = e.lhs.dtype;
  }

  // if expression visitor
  public void visit(IfExp e, int level) {
    level++;
    if (showTable) { indent(level); System.out.println("Entering a new IF block:"); }
    if (e.e != null) {
      e.e.accept(this, level+1);
      int condType = getType(e.e.dtype);
      if (condType != NameTy.BOOL && condType != NameTy.INT) {
          error(e.e.row, e.e.col, "If condition must be bool or int");
      }
    }
    if (e.thenpart != null) e.thenpart.accept(this, level+1);
    if (e.elsepart != null) e.elsepart.accept(this, level+1);
    e.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
    if (showTable) { indent(level); System.out.println("Leaving the IF block"); }
  }

  // while expression visitor
  public void visit(WhileExp e, int level) {
    level++;
    if (showTable) { indent(level); System.out.println("Entering a new WHILE block:"); }
    if (e.e != null) e.e.accept(this, level+1);
    if (e.body != null) e.body.accept(this, level+1);
    e.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
    if (showTable) { indent(level); System.out.println("Leaving the WHILE block"); }
  }

  // return expression visitor
  public void visit(ReturnExp e, int level) {
    if (e.exp != null)
      e.exp.accept(this, level);

    if (currentFunction != null && e.exp != null) {
      int expected = getType(currentFunction);
      int actual = getType(e.exp.dtype);

      if (expected != actual)
        error(e.row, e.col, "Return type mismatch");
    }
  }

  // compound expression visitor
  public void visit(CompoundExp e, int level) {
    if (e.decs != null) e.decs.accept(this, level);
    if (e.exps != null) e.exps.accept(this, level);
    delete(level);
    e.dtype = new SimpleDec(0,0, new NameTy(0,0,NameTy.VOID), "");
  }

  // function dec visitor
  public void visit(FunctionDec d, int level) {
    // check for main function
    if (d.func.equals("main")) {
        foundMain = true;
    }
    if (!showTable) { // only insert in first pass
        insert(d.func, d, level);
    }

    if (d.body instanceof NilExp) return;

    level++;
    if (showTable) {
      indent(level);
      System.out.println("Entering scope for function " + d.func);
    }

    if (d.params != null)
        for (VarDecList c = d.params; c != null; c = c.tail)
            if (c.head != null) c.head.accept(this, level);

    FunctionDec prev = currentFunction;
    currentFunction = d;

    if (d.body instanceof CompoundExp) {
        CompoundExp body = (CompoundExp) d.body;
        if (body.decs != null) body.decs.accept(this, level);
        if (body.exps != null) body.exps.accept(this, level);
    } else {
        d.body.accept(this, level);
    }

    currentFunction = prev;

    if (showTable) {
        indent(level);
        System.out.println("Leaving scope for function " + d.func);
    }

    if (!showTable) delete(level); // only delete after first pass
  }

  // simple declaration visitor
  public void visit(SimpleDec d, int level) {
    if (d.typ.typ == NameTy.VOID) {
      error(d.row, d.col, "Variable '" + d.name + "' cannot be void");
      d.typ = new NameTy(d.row, d.col, NameTy.INT);
    }
    insert(d.name, d, level);
    if (showTable) {
      indent(level);
      System.out.println(typeName(getType(d)) + " " +  d.name);
    }
  }

  // array declaration visitor
  public void visit(ArrayDec d, int level) {
    if (d.typ.typ == NameTy.VOID) {
      error(d.row, d.col, "Array '" + d.name + "' cannot be void");
      d.typ = new NameTy(d.row, d.col, NameTy.INT);
    }
    insert(d.name, d, level);

    if (showTable) {
      indent(level);

      int length = d.size;

      System.out.println(typeName(getType(d)) + " " + d.name + "[" + length + "]");
    }
  }
}
