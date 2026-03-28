JAVA=java
JAVAC=javac
CLASSPATH=-cp /usr/share/java/java-cup-0.11b.jar:/usr/share/java/java-cup-0.11b-runtime.jar:.
JFLEX=jflex
CUP=$(JAVA) $(CLASSPATH) java_cup.Main

all: CM.class

CM.class: absyn/*.java absyn/semantics/*.java absyn/codegen/*.java parser.java sym.java Lexer.java Scanner.java CM.java
	$(JAVAC) $(CLASSPATH) absyn/*.java absyn/semantics/*.java absyn/codegen/*.java parser.java sym.java Lexer.java Scanner.java CM.java

Lexer.java: cm.flex
	$(JFLEX) cm.flex

parser.java: cm.cup
#$(CUP) -dump -expect 3 cm.cup
#$(CUP) -expect 1 cm.cup
	$(CUP) -expect 3 cm.cup

clean:
	rm -f parser.java Lexer.java sym.java *.class absyn/*.class absyn/semantics/*.class absyn/codegen/*.class *~

scan: CM.class
	$(JAVA) $(CLASSPATH) Scanner < $(FILE)

parse: CM.class
	$(JAVA) $(CLASSPATH) CM $(FLAGS) $(FILE)

run: CM.class
	$(JAVA) $(CLASSPATH) CM $(FLAGS) $(FILE)