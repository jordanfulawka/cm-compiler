package absyn;

public class SimpleVar extends Var {
  public String name;
  public SimpleDec def;

  public SimpleVar(int row, int col, String name) {
    this.row = row;
    this.col = col;
    this.name = name;
    this.def = null; // set by semantic analyzer
  }

  @Override
  public void accept(AbsynVisitor visitor, int level, boolean isAddr) {
    visitor.visit(this, level, isAddr);
  }
}