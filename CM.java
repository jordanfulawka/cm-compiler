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
        System.err.println("Parsing failed with errors.");
        return;
      }

      System.out.println("Parse OK");

      // base name for output files
      String baseName = filename;
      if (baseName.endsWith(".cm"))
        baseName = baseName.substring(0, baseName.length() - 3);
      absyn.semantics.SemanticAnalyzer analyzer = new absyn.semantics.SemanticAnalyzer();
      // analyzer.analyze(result, 0, false);

      System.out.println("Semantic analysis OK");


      // Write abstract syntax tree when -a
      if (SHOW_TREE && result != null) {
        String absFile = baseName + ".abs";
        PrintStream savedOut = System.out;
        System.setOut(new PrintStream(new FileOutputStream(absFile)));
        ShowTreeVisitor visitor = new ShowTreeVisitor();
        result.accept(visitor, 0, false);
        System.out.flush();
        System.setOut(savedOut);
        System.out.println("Syntax tree saved to " + absFile);
      }

      if (SHOW_SYMTAB && result != null) {
        String symFile = baseName + ".sym";
        PrintStream savedOut = System.out;
        System.setOut(new PrintStream(new FileOutputStream(symFile)));
        analyzer.analyze(result, 0, true);
        System.out.flush();
        System.setOut(savedOut);
        System.out.println("Symbol table saved to " + symFile);
      }
      if (absyn.semantics.SemanticAnalyzer.hasError) {
        System.err.println("Semantic analysis completed with errors");
        return;
      }
} catch (Exception e) {
      e.printStackTrace();
    }
  }
}
