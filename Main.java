import java.io.*;
import absyn.*;
import java_cup.runtime.Symbol;

class Main {
  public static boolean SHOW_TREE = false;
  static public void main(String argv[]) {
    try {
      String filename = null;
      for (String arg : argv) {
        if (arg.equals("-a")) {
          SHOW_TREE = true;
        } else {
          filename = arg;
        }
      }

      if (filename == null) {
        System.err.println("Usage: CM [-a] <filename>");
        System.exit(1);
      }

      parser p = new parser(new Lexer(new FileReader(filename)));
      DecList result = (DecList)(p.parse().value);

      if (parser.valid) {
        System.out.println("Parse OK");
      } else {
        System.out.println("Parse completed with errors");
      }

      if (SHOW_TREE && result != null) {
        System.out.println("Abstract syntax tree:");
        AbsynVisitor visitor = new ShowTreeVisitor();
        result.accept(visitor, 0);
      }
    } catch (Exception e) {
      e.printStackTrace();
    }
  }
}