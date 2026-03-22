package absyn;

public class IndexVar extends Var {
  public String name;
  public Exp index;
  public ArrayDec def;

  public IndexVar(int row, int col, String name, Exp index) {
    this.row = row;
    this.col = col;
    this.name = name;
    this.index = index;
    this.def = null;
  }

  @Override
  public void accept(AbsynVisitor visitor, int level, boolean isAddr) {
    visitor.visit(this, level, isAddr);
  }
}