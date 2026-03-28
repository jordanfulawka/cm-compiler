import java.io.*;
import absyn.*;
import absyn.codegen.CodeGenerator;
import java_cup.runtime.Symbol;

class CM {
  public static boolean SHOW_TREE   = false;
  public static boolean SHOW_SYMTAB = false;
  public static boolean GEN_CODE    = false;

  static public void main(String argv[]) {
    try {
      String filename = null;
      for (String arg : argv) {
        if      (arg.equals("-a")) SHOW_TREE   = true;
        else if (arg.equals("-s")) SHOW_SYMTAB = true;
        else if (arg.equals("-c")) GEN_CODE    = true;
        else                       filename    = arg;
      }

      if (filename == null) {
        System.err.println("Usage: CM [-a] [-s] [-c] <filename>");
        System.exit(1);
      }

      parser p = new parser(new Lexer(new FileReader(filename)));
      DecList result = (DecList)(p.parse().value);

      if (!parser.valid) {
        System.err.println("Parsing failed with errors.");
        return;
      }

      System.out.println("Parse OK");

      // Base name for output files
      String baseName = filename;
      if (baseName.endsWith(".cm"))
        baseName = baseName.substring(0, baseName.length() - 3);

      absyn.semantics.SemanticAnalyzer analyzer = new absyn.semantics.SemanticAnalyzer();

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
      } else {
        analyzer.analyze(result, 0, false);
      }

      if (absyn.semantics.SemanticAnalyzer.hasError) {
        System.err.println("Semantic analysis completed with errors.");
        return;
      }

      System.out.println("Semantic analysis OK");

      if (GEN_CODE && result != null) {
        String tmFile = baseName + ".tm";
        PrintWriter pw = new PrintWriter(new FileWriter(tmFile));
        CodeGenerator cg = new CodeGenerator(pw);
        cg.generate(result);
        pw.close();
        System.out.println("Code saved to " + tmFile);
      }

    } catch (Exception e) {
      e.printStackTrace();
    }
  }
}
