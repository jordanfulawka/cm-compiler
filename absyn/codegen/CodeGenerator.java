package absyn.codegen;

import absyn.*;
import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class CodeGenerator implements AbsynVisitor {

    private static final int ac  = 0;
    private static final int ac1 = 1;
    private static final int fp  = 5;
    private static final int gp  = 6;
    private static final int pc  = 7;

    private static final int ofpFO  =  0;
    private static final int retFO  = -1;
    private static final int initFO = -2;

    private PrintWriter out;
    private int emitLoc      = 0;
    private int highEmitLoc  = 0;
    private int globalOffset = 0;
    private int mainEntry    = -1;
    private int inputEntry   = -1;
    private int outputEntry  = -1;

    private HashMap<String, ArrayList<Dec>> symTable = new HashMap<>();

    private HashMap<Integer, String> pendingCallPatches = new HashMap<>();

    public CodeGenerator(PrintWriter out) {
        this.out = out;
    }

    private void emitRO(String op, int r, int s, int t, String comment) {
        out.printf("%3d:  %5s %d,%d,%d \t%s%n", emitLoc, op, r, s, t, comment);
        emitLoc++;
        if (highEmitLoc < emitLoc) highEmitLoc = emitLoc;
    }

    private void emitRM(String op, int r, int d, int s, String comment) {
        out.printf("%3d:  %5s %d,%d(%d) \t%s%n", emitLoc, op, r, d, s, comment);
        emitLoc++;
        if (highEmitLoc < emitLoc) highEmitLoc = emitLoc;
    }

    private void emitRM_Abs(String op, int r, int a, String comment) {
        out.printf("%3d:  %5s %d,%d(%d) \t%s%n", emitLoc, op, r, a - (emitLoc + 1), pc, comment);
        emitLoc++;
        if (highEmitLoc < emitLoc) highEmitLoc = emitLoc;
    }

    private int emitSkip(int distance) {
        int i = emitLoc;
        emitLoc += distance;
        if (highEmitLoc < emitLoc) highEmitLoc = emitLoc;
        return i;
    }

    private void emitBackup(int loc) {
        emitLoc = loc;
    }

    private void emitRestore() {
        emitLoc = highEmitLoc;
    }

    private void insertSym(String name, Dec dec) {
        symTable.computeIfAbsent(name, k -> new ArrayList<>()).add(0, dec);
    }

    private Dec lookupSym(String name) {
        ArrayList<Dec> list = symTable.get(name);
        return (list != null && !list.isEmpty()) ? list.get(0) : null;
    }

    private void deleteSym(int nestLevel) {
        for (ArrayList<Dec> list : symTable.values()) {
            while (!list.isEmpty()) {
                Dec d = list.get(0);
                int lvl = nestLevelOf(d);
                if (lvl == nestLevel) list.remove(0);
                else break;
            }
        }
    }

    private int nestLevelOf(Dec d) {
        if (d instanceof SimpleDec) return ((SimpleDec) d).nestLevel;
        if (d instanceof FunctionDec) return 0;
        return -1;
    }


    public void generate(DecList program) {

        emitRM("LD",  gp, 0, ac, "load gp with maxaddress");
        emitRM("LDA", fp, 0, gp, "copy gp to fp");
        emitRM("ST",  ac, 0, ac, "clear location 0");

        int savedLoc = emitSkip(1);

        inputEntry = emitLoc;
        emitRM("ST", ac, retFO, fp, "input: store return addr");
        emitRO("IN", ac, 0, 0,      "input: read integer");
        emitRM("LD", pc, retFO, fp, "input: return to caller");

        outputEntry = emitLoc;
        emitRM("ST",  ac, retFO,  fp, "output: store return addr");
        emitRM("LD",  ac, initFO, fp, "output: load argument");
        emitRO("OUT", ac, 0, 0,       "output: print integer");
        emitRM("LD",  pc, retFO,  fp, "output: return to caller");

        int afterIO = emitSkip(0);
        emitBackup(savedLoc);
        emitRM_Abs("LDA", pc, afterIO, "jump around i/o code");
        emitRestore();

        if (program != null) program.accept(this, 0, false);

        if (!pendingCallPatches.isEmpty()) {
            int savedEnd = emitLoc;
            for (Map.Entry<Integer, String> e : pendingCallPatches.entrySet()) {
                Dec d = lookupSym(e.getValue());
                if (d instanceof FunctionDec) {
                    emitBackup(e.getKey());
                    emitRM_Abs("LDA", pc, ((FunctionDec)d).funaddr, "call: jump (backpatched)");
                }
            }
            emitLoc = savedEnd;
        }

        if (mainEntry == -1) {
            System.err.println("Code generation error: no main function");
            return;
        }

        emitRM("ST",  fp, globalOffset + ofpFO, fp, "finale: push ofp");
        emitRM("LDA", fp, globalOffset, fp, "finale: push frame");
        emitRM("LDA", ac, 1, pc, "finale: load return ptr");
        emitRM_Abs("LDA", pc, mainEntry, "finale: jump to main");
        emitRM("LD",  fp, ofpFO, fp, "finale: pop frame");
        emitRO("HALT", 0, 0, 0, "");

        out.flush();
    }


    @Override public void visit(DecList list, int level, boolean isAddr) {
        for (DecList c = list; c != null; c = c.tail)
            if (c.head != null) c.head.accept(this, level, false);
    }

    @Override public void visit(VarDecList list, int level, boolean isAddr) {
        for (VarDecList c = list; c != null; c = c.tail)
            if (c.head != null) c.head.accept(this, level, false);
    }

    @Override public void visit(ExpList list, int level, boolean isAddr) {
        for (ExpList c = list; c != null; c = c.tail)
            if (c.head != null) c.head.accept(this, level, false);
    }

    @Override public void visit(NameTy n, int level, boolean isAddr) {}

    @Override
    public void visit(SimpleDec dec, int level, boolean isAddr) {
        if (level != 0) return;
        dec.nestLevel = 0;
        // globalOffset--;
        dec.offset    = globalOffset;
        globalOffset--;
        insertSym(dec.name, dec);
    }

    @Override
    public void visit(ArrayDec dec, int level, boolean isAddr) {
        if (level != 0) return;
        dec.nestLevel = 0;
        // globalOffset -= dec.size;
        dec.offset = globalOffset;
        globalOffset -= dec.size;
        insertSym(dec.name, dec);
    }

    @Override
    public void visit(FunctionDec dec, int level, boolean isAddr) {
        if (dec.body instanceof NilExp) return; // prototype only

        int savedLoc = emitSkip(1);

        dec.funaddr = emitLoc;
        insertSym(dec.func, dec);

        if (dec.func.equals("main")) mainEntry = dec.funaddr;

        emitRM("ST", ac, retFO, fp, dec.func + ": store return addr");

        int frameOffset = initFO;
        for (VarDecList p = dec.params; p != null; p = p.tail) {
            if (p.head instanceof SimpleDec) {
                SimpleDec sd = (SimpleDec) p.head;
                sd.nestLevel = 1;
                sd.offset    = frameOffset;
                frameOffset--;
                insertSym(sd.name, sd);
            } else if (p.head instanceof ArrayDec) {
                ArrayDec arrayDec = (ArrayDec) p.head;
                arrayDec.nestLevel = 1;
                arrayDec.offset = frameOffset;
                frameOffset--;
                insertSym(arrayDec.name, arrayDec);
            }
        }

        if (dec.body instanceof CompoundExp) {
            genCompound((CompoundExp) dec.body, frameOffset, 1);
        } else if (dec.body != null) {
            dec.body.accept(this, frameOffset, false);
        }

        emitRM("LD", pc, retFO, fp, dec.func + ": return to caller");

        for (VarDecList p = dec.params; p != null; p = p.tail) {
            if (p.head instanceof SimpleDec) deleteSym(1);
        }

        int afterFunc = emitSkip(0);
        emitBackup(savedLoc);
        emitRM_Abs("LDA", pc, afterFunc, "jump around function " + dec.func);
        emitRestore();
    }


    private int genCompound(CompoundExp exp, int frameOffset, int nestLevel) {

        if (exp.decs != null) {
            for (VarDecList d = exp.decs; d != null; d = d.tail) {
                if (d.head instanceof SimpleDec) {
                    SimpleDec sd = (SimpleDec) d.head;
                    sd.nestLevel = nestLevel;
                    sd.offset    = frameOffset;
                    frameOffset--;
                    insertSym(sd.name, sd);
                } else if (d.head instanceof ArrayDec) {
                    ArrayDec arrayDec = (ArrayDec) d.head;
                    arrayDec.nestLevel = nestLevel;
                    arrayDec.offset = frameOffset;
                    frameOffset -= arrayDec.size;
                    insertSym(arrayDec.name, arrayDec);
                }
            }
        }

        if (exp.exps != null) {
            for (ExpList e = exp.exps; e != null; e = e.tail) {
                if (e.head != null) e.head.accept(this, frameOffset, false);
            }
        }

        if (exp.decs != null) {
            for (VarDecList d = exp.decs; d != null; d = d.tail) {
                if (d.head instanceof SimpleDec)
                    deleteSym(((SimpleDec) d.head).nestLevel);
            }
        }

        return frameOffset;
    }

    @Override
    public void visit(CompoundExp exp, int level, boolean isAddr) {
        genCompound(exp, level, 1);
    }

    @Override
    public void visit(SimpleVar var, int level, boolean isAddr) {
        Dec dec = lookupSym(var.name);
        if (dec == null) return;

        int baseReg, offset;
        if (dec instanceof SimpleDec) {
            SimpleDec sd = (SimpleDec) dec;
            baseReg = (sd.nestLevel == 0) ? gp : fp;
            offset  = sd.offset;
        } else return;

        if (isAddr) {
            emitRM("LDA", ac, offset, baseReg, "addr of " + var.name);
        } else {
            emitRM("LD",  ac, offset, baseReg, "load " + var.name);
        }
        emitRM("ST", ac, level, fp, "store result for " + var.name);
    }

    @Override
    public void visit(IndexVar var, int level, boolean isAddr) {
        Dec dec = lookupSym(var.name);
        if (!(dec instanceof ArrayDec)) return;
        ArrayDec arrayDec = (ArrayDec) dec;

        int baseReg = (arrayDec.nestLevel == 0) ? gp : fp;

        // depending on global or local/parameter, load load as address or load as value
        if (arrayDec.nestLevel == 0) {
            emitRM("LDA", ac, arrayDec.offset, baseReg, "load base address of " + var.name);
        } else {
            emitRM("LD", ac, arrayDec.offset, baseReg, "load base address of " + var.name);
        }
        emitRM("ST", ac, level - 1, fp, "store array base addr");

        var.index.accept(this, level - 2, false);
        emitRM("LD", ac, level - 2, fp, "load array index");

        // for index < 0
        int skipHalt1 = emitSkip(1);
        emitRM("LDC", ac, -20000, 0, "error code: index below 0");
        emitRO("OUT", ac, 0, 0, "print error code");
        emitRO("HALT", 0, 0, 0, "halt: index below 0");
        int restoreHalt1 = emitLoc;
        emitBackup(skipHalt1);
        emitRM_Abs("JGE", ac, restoreHalt1, "skip halt if index >= 0");
        emitRestore();

        if (arrayDec.size > 0) {
            emitRM("LDC", ac1, arrayDec.size, 0, "load array size");
            emitRO("SUB", ac, ac, ac1, "index - size");
            // for index > size
            int skipHalt2 = emitSkip(1);
            emitRM("LDC", ac, -10000, 0, "error code: index above bound");
            emitRO("OUT", ac, 0, 0, "print error code");
            emitRO("HALT", 0, 0, 0, "halt: index above bound");
            int restoreHalt2 = emitLoc;
            emitBackup(skipHalt2);
            emitRM_Abs("JLT", ac, restoreHalt2, "skip halt if index < size");
            emitRestore();

            emitRM("LD", ac, level - 2, fp, "reload array index");
        }

        emitRM("LD", ac1, level - 1, fp, "load array base addr");
        emitRO("SUB", ac, ac1, ac, "base - index = element address");
        emitRM("ST", ac, level, fp, "store element address");

        if (!isAddr) {
            emitRM("LD", ac, level, fp, "load element address");
            emitRM("LD", ac, 0, ac, "dereference, load element value");
            emitRM("ST", ac, level, fp, "store element value");
        }
    }

    @Override public void visit(NilExp e, int level, boolean isAddr) {}

    @Override
    public void visit(IntExp exp, int level, boolean isAddr) {
        emitRM("LDC", ac, exp.value, 0, "load int constant " + exp.value);
        emitRM("ST",  ac, level, fp,    "store constant");
    }

    @Override
    public void visit(BoolExp exp, int level, boolean isAddr) {
        emitRM("LDC", ac, exp.value ? 1 : 0, 0, "load bool " + exp.value);
        emitRM("ST",  ac, level, fp,             "store bool");
    }

    @Override
    public void visit(VarExp exp, int level, boolean isAddr) {
        if (exp.variable != null)
            exp.variable.accept(this, level, isAddr);
    }

    @Override
    public void visit(AssignExp exp, int level, boolean isAddr) {

        exp.lhs.accept(this, level - 1, true);
        exp.rhs.accept(this, level - 2, false);

        emitRM("LD",  ac,  level - 1, fp, "load lhs address");
        emitRM("LD",  ac1, level - 2, fp, "load rhs value");
        emitRM("ST",  ac1, 0, ac,         "store rhs to lhs address");
        emitRM("ST",  ac1, level, fp,     "assignment result");
    }

    @Override
    public void visit(OpExp exp, int level, boolean isAddr) {

        if (exp.op == OpExp.NOT) {
            exp.right.accept(this, level - 1, false);
            emitRM("LD",  ac,  level - 1, fp, "load operand");
            emitRM("LDC", ac1, 1, 0,          "load 1 for NOT");
            emitRO("SUB", ac,  ac1, ac,       "NOT: 1 - operand");
            emitRM("ST",  ac,  level, fp,     "store NOT result");
            return;
        }

        if (exp.op == OpExp.UMINUS) {
            exp.right.accept(this, level - 1, false);
            emitRM("LD",  ac,  level - 1, fp, "load operand");
            emitRM("LDC", ac1, 0, 0,          "load 0 for UMINUS");
            emitRO("SUB", ac,  ac1, ac,       "UMINUS: 0 - operand");
            emitRM("ST",  ac,  level, fp,     "store UMINUS result");
            return;
        }

        exp.left.accept(this,  level - 1, false);
        exp.right.accept(this, level - 2, false);
        emitRM("LD", ac,  level - 1, fp, "load left operand");
        emitRM("LD", ac1, level - 2, fp, "load right operand");

        switch (exp.op) {
            case OpExp.PLUS:
                emitRO("ADD", ac, ac, ac1, "op +");
                emitRM("ST", ac, level, fp, "store +");
                break;
            case OpExp.MINUS:
                emitRO("SUB", ac, ac, ac1, "op -");
                emitRM("ST", ac, level, fp, "store -");
                break;
            case OpExp.MUL:
                emitRO("MUL", ac, ac, ac1, "op *");
                emitRM("ST", ac, level, fp, "store *");
                break;
            case OpExp.DIV:
                emitRO("DIV", ac, ac, ac1, "op /");
                emitRM("ST", ac, level, fp, "store /");
                break;
            default:
                emitComparison(exp.op, level);
        }
    }

    private void emitComparison(int op, int level) {
        emitRO("SUB", ac, ac, ac1, "compare: left - right");
        emitRM("LDC", ac1, 1, 0,   "assume true");
        int jmpLoc = emitSkip(1); 
        emitRM("LDC", ac1, 0, 0,   "set false");
        int afterFalse = emitLoc;
        emitBackup(jmpLoc);
        switch (op) {
            case OpExp.LT:  emitRM_Abs("JLT", ac, afterFalse, "skip false if <");  break;
            case OpExp.LE:  emitRM_Abs("JLE", ac, afterFalse, "skip false if <="); break;
            case OpExp.GT:  emitRM_Abs("JGT", ac, afterFalse, "skip false if >");  break;
            case OpExp.GE:  emitRM_Abs("JGE", ac, afterFalse, "skip false if >="); break;
            case OpExp.EQ:  emitRM_Abs("JEQ", ac, afterFalse, "skip false if =="); break;
            case OpExp.NE:  emitRM_Abs("JNE", ac, afterFalse, "skip false if !="); break;
            case OpExp.AND: emitRM_Abs("JNE", ac, afterFalse, "AND: nonzero"); break;
            case OpExp.OR:  emitRM_Abs("JNE", ac, afterFalse, "OR: nonzero");  break;
            default:        emitRM_Abs("JEQ", ac, afterFalse, "cmp"); break;
        }
        emitRestore();
        emitRM("LDA", ac, 0, ac1, "move bool result to ac");
        emitRM("ST",  ac, level, fp, "store comparison result");
    }

    @Override
    public void visit(IfExp exp, int level, boolean isAddr) {
        // Condition → level-1
        exp.e.accept(this, level - 1, false);
        emitRM("LD", ac, level - 1, fp, "load if condition");

        int jmpFalse = emitSkip(1);

        exp.thenpart.accept(this, level - 1, false);

        boolean hasElse = exp.elsepart != null && !(exp.elsepart instanceof NilExp);
        if (hasElse) {
            int jmpPast = emitSkip(1);

            int elseLoc = emitLoc;
            emitBackup(jmpFalse);
            emitRM_Abs("JEQ", ac, elseLoc, "if: jump to else");
            emitRestore();

            exp.elsepart.accept(this, level - 1, false);

            int afterElse = emitLoc;
            emitBackup(jmpPast);
            emitRM_Abs("LDA", pc, afterElse, "if: jump past else");
            emitRestore();
        } else {
            int afterThen = emitLoc;
            emitBackup(jmpFalse);
            emitRM_Abs("JEQ", ac, afterThen, "if: jump past then");
            emitRestore();
        }
    }

    @Override
    public void visit(WhileExp exp, int level, boolean isAddr) {
        int loopTop = emitLoc;

        exp.e.accept(this, level - 1, false);
        emitRM("LD", ac, level - 1, fp, "load while condition");

        int jmpExit = emitSkip(1);

        exp.body.accept(this, level - 1, false);
        emitRM_Abs("LDA", pc, loopTop, "while: jump back to top");

        int afterLoop = emitLoc;
        emitBackup(jmpExit);
        emitRM_Abs("JEQ", ac, afterLoop, "while: exit on false");
        emitRestore();
    }

    @Override
    public void visit(ReturnExp exp, int level, boolean isAddr) {
        if (exp.exp != null && !(exp.exp instanceof NilExp)) {
            exp.exp.accept(this, level, false);
            emitRM("LD", ac, level, fp, "load return value");
        }
        emitRM("LD", pc, retFO, fp, "return to caller");
    }

    @Override
    public void visit(CallExp exp, int level, boolean isAddr) {

        if (exp.func.equals("input")) {
            emitRM("ST",  fp, level + ofpFO, fp, "call input: push ofp");
            emitRM("LDA", fp, level, fp,          "call input: push frame");
            emitRM("LDA", ac, 1, pc,              "call input: load return addr");
            emitRM_Abs("LDA", pc, inputEntry,     "call input: jump");
            emitRM("LD",  fp, ofpFO, fp,          "call input: pop frame");
            emitRM("ST",  ac, level, fp,          "store input() result");
            return;
        }

        // Built-in: output(x)
        if (exp.func.equals("output")) {
            if (exp.args != null)
                exp.args.head.accept(this, level + initFO, false);
            emitRM("ST",  fp, level + ofpFO, fp, "call output: push ofp");
            emitRM("LDA", fp, level, fp,          "call output: push frame");
            emitRM("LDA", ac, 1, pc,              "call output: load return addr");
            emitRM_Abs("LDA", pc, outputEntry,    "call output: jump");
            emitRM("LD",  fp, ofpFO, fp,          "call output: pop frame");
            return;
        }

        if (!(exp.dtype instanceof FunctionDec)) return;
        FunctionDec fDec = (FunctionDec) exp.dtype;

        int argSlot = level + initFO;
        for (ExpList a = exp.args; a != null; a = a.tail) {
            // Check if this argument is an array being passed by reference
            if (a.head instanceof VarExp) {
                VarExp ve = (VarExp) a.head;
                if (ve.variable instanceof SimpleVar) {
                    Dec d = lookupSym(((SimpleVar) ve.variable).name);
                    if (d instanceof ArrayDec) {
                        ArrayDec ad = (ArrayDec) d;
                        int base = (ad.nestLevel == 0) ? gp : fp;
                        if (ad.nestLevel == 0) {
                            emitRM("LDA", ac, ad.offset, base, "pass array base address");
                        } else {
                            emitRM("LD", ac, ad.offset, base, "pass array base address");
                        }
                        emitRM("ST", ac, argSlot, fp, "store array arg");
                        argSlot--;
                        continue;
                    }
                }
            }
            a.head.accept(this, argSlot, false);
            argSlot--;
        }

        emitRM("ST",  fp, level + ofpFO, fp, "call " + exp.func + ": push ofp");
        emitRM("LDA", fp, level, fp,          "call " + exp.func + ": push frame");
        emitRM("LDA", ac, 1, pc,              "call " + exp.func + ": load return addr");
        if (fDec.funaddr == -1) {
            int callLoc = emitSkip(1);
            pendingCallPatches.put(callLoc, exp.func);
        } else {
            emitRM_Abs("LDA", pc, fDec.funaddr, "call " + exp.func + ": jump to function");
        }
        emitRM("LD",  fp, ofpFO, fp,          "call " + exp.func + ": pop frame");
        emitRM("ST",  ac, level, fp,          "store return value of " + exp.func);
    }
}
