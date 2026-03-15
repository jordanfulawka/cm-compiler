import java.io.*;
import absyn.*;
import java_cup.runtime.Symbol;

class CM {
  public static boolean SHOW_TREE = false;
  public static boolean SHOW_SYMTAB = false;
  static public void main(String argv[]) {
    try {
      String filename = null;
      for (String arg : argv) {
        if (arg.equals("-a")) {
          SHOW_TREE = true;
        } else if (arg.equals("-s")) {
          SHOW_SYMTAB = true;
        } else {
          filename = arg;
        }
      }

      if (filename == null) {
        System.err.println("Usage: CM [-a] [-s] <filename>");
        System.exit(1);
      }

      parser p = new parser(new Lexer(new FileReader(filename)));
      DecList result = (DecList)(p.parse().value);

      if (!parser.valid) {
        System.out.println("Parse completed with errors");
        return;
      }

      System.out.println("Parse OK");

      // base name for output files
      String baseName = filename;
      if (baseName.endsWith(".cm"))
        baseName = baseName.substring(0, baseName.length() - 3);

      // Write abstract syntax tree when -a
      if (SHOW_TREE && result != null) {
        ShowTreeVisitor visitor = new ShowTreeVisitor();
        result.accept(visitor, 0);
      }

      // Semantic analysis
      absyn.semantics.SemanticAnalyzer analyzer = new absyn.semantics.SemanticAnalyzer();
      analyzer.setShowTable(SHOW_SYMTAB);
      analyzer.analyze(result, 0, SHOW_SYMTAB);

      if (absyn.semantics.SemanticAnalyzer.hasError)
        System.out.println("Semantic analysis completed with errors");
      else
        System.out.println("Semantic analysis OK");

    } catch (Exception e) {
      e.printStackTrace();
    }
  }
}
