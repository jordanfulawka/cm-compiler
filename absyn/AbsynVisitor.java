package absyn;

public interface AbsynVisitor {

  void visit(DecList decList, int level, boolean isAddr);
  void visit(VarDecList varDecList, int level, boolean isAddr);
  void visit(ExpList expList, int level, boolean isAddr);

  void visit(NameTy nameTy, int level, boolean isAddr);

  void visit(SimpleVar simpleVar, int level, boolean isAddr);
  void visit(IndexVar indexVar, int level, boolean isAddr);

  void visit(NilExp nilExp, int level, boolean isAddr);
  void visit(IntExp intExp, int level, boolean isAddr);
  void visit(BoolExp boolExp, int level, boolean isAddr);
  void visit(VarExp varExp, int level, boolean isAddr);
  void visit(CallExp callExp, int level, boolean isAddr);
  void visit(OpExp opExp, int level, boolean isAddr);
  void visit(AssignExp assignExp, int level, boolean isAddr);
  void visit(IfExp ifExp, int level, boolean isAddr);
  void visit(WhileExp whileExp, int level, boolean isAddr);
  void visit(ReturnExp returnExp, int level, boolean isAddr);
  void visit(CompoundExp compoundExp, int level, boolean isAddr);

  void visit(FunctionDec functionDec, int level, boolean isAddr);
  void visit(SimpleDec simpleDec, int level, boolean isAddr);
  void visit(ArrayDec arrayDec, int level, boolean isAddr);
}