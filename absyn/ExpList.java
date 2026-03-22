package absyn;

public class ExpList extends Absyn {
  public Exp head;
  public ExpList tail;

  public ExpList(int row, int col, Exp head, ExpList tail) {
    this.row = row;
    this.col = col;
    this.head = head;
    this.tail = tail;
  }

  @Override
  public void accept(AbsynVisitor visitor, int level, boolean isAddr) {
    visitor.visit(this, level, isAddr);
  }
}