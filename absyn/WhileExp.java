package absyn;

public class WhileExp extends Exp {
  public Exp e;
  public Exp body;

  public WhileExp(int row, int col, Exp e, Exp body) {
    this.row = row;
    this.col = col;
    this.e = e;
    this.body = body;
  }

  @Override
  public void accept(AbsynVisitor visitor, int level, boolean isAddr) {
    visitor.visit(this, level, isAddr);
  }
}