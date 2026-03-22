package absyn;

public class SimpleDec extends VarDec {
  public NameTy typ;
  public String name;
  public int nestLevel;
  public int offset;

  public SimpleDec(int row, int col, NameTy typ, String name) {
    this.row = row;
    this.col = col;
    this.typ = typ;
    this.name = name;
    this.nestLevel = -1;
    this.offset = 0;
  }

  @Override
  public void accept(AbsynVisitor visitor, int level, boolean isAddr) {
    visitor.visit(this, level, isAddr);
  }
}