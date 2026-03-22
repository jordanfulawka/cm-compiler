package absyn;

public class IfExp extends Exp {
  public Exp e;
  public Exp thenpart;
  public Exp elsepart;

  public IfExp(int row, int col, Exp e, Exp thenpart, Exp elsepart) {
    this.row = row;
    this.col = col;
    this.e = e;
    this.thenpart = thenpart;
    this.elsepart = elsepart;
  }

  @Override
  public void accept(AbsynVisitor visitor, int level, boolean isAddr) {
    visitor.visit(this, level, isAddr);
  }
}