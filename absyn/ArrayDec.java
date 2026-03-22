package absyn;

public class ArrayDec extends VarDec {
  public NameTy typ;
  public String name;
  public int size;
  public int nestLevel;
  public int offset;

  public ArrayDec(int row, int col, NameTy typ, String name, int size) {
    this.row = row;
    this.col = col;
    this.typ = typ;
    this.name = name;
    this.size = size;
    this.nestLevel = -1;
    this.offset = 0;
  }

  @Override
  public void accept(AbsynVisitor visitor, int level, boolean isAddr) {
    visitor.visit(this, level, isAddr);
  }
}