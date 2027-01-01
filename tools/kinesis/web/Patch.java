import org.objectweb.asm.*;
import java.util.function.*;
import java.util.zip.*;
import java.nio.file.*;
/** Takes the two things out of JOML that a browser does not have: raw memory and fused multiply-add. */
public class Patch {
  static void patch(String jar, String out, String cls, BiFunction<String, MethodVisitor, Boolean> body) throws Exception {
    byte[] in; try (ZipFile z = new ZipFile(jar)) { in = z.getInputStream(z.getEntry(cls + ".class")).readAllBytes(); }
    ClassWriter w = new ClassWriter(0);
    new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9, w) {
      @Override public MethodVisitor visitMethod(int f, String n, String d, String s, String[] e) { MethodVisitor m = super.visitMethod(f, n, d, s, e); return body.apply(n + d, m) ? null : m; }
    }, 0);
    Path o = Path.of(out, cls + ".class"); Files.createDirectories(o.getParent()); Files.write(o, w.toByteArray());
  }
  public static void main(String[] a) throws Exception {
    patch(a[0], a[1], "org/joml/MemUtil", (n, m) -> {
      if (!n.startsWith("createInstance")) return false;
      m.visitCode(); m.visitTypeInsn(Opcodes.NEW, "org/joml/MemUtil$MemUtilNIO"); m.visitInsn(Opcodes.DUP);
      m.visitMethodInsn(Opcodes.INVOKESPECIAL, "org/joml/MemUtil$MemUtilNIO", "<init>", "()V", false); m.visitInsn(Opcodes.ARETURN); m.visitMaxs(2, 0); m.visitEnd(); return true;
    });
    patch(a[0], a[1], "org/joml/Math", (n, m) -> {
      boolean f = n.equals("fma(FFF)F"), d = n.equals("fma(DDD)D"); if (!f && !d) return false;
      m.visitCode(); int l = f ? Opcodes.FLOAD : Opcodes.DLOAD, s = f ? 1 : 2;
      m.visitVarInsn(l, 0); m.visitVarInsn(l, s); m.visitInsn(f ? Opcodes.FMUL : Opcodes.DMUL); m.visitVarInsn(l, 2 * s); m.visitInsn(f ? Opcodes.FADD : Opcodes.DADD); m.visitInsn(f ? Opcodes.FRETURN : Opcodes.DRETURN); m.visitMaxs(4, 6); m.visitEnd(); return true;
    });
    patch(a[0], a[1], "org/joml/Options", (n, m) -> {
      if (!n.startsWith("decimalFormat")) return false;
      m.visitCode(); m.visitInsn(Opcodes.ACONST_NULL); m.visitInsn(Opcodes.ARETURN); m.visitMaxs(1, 0); m.visitEnd(); return true;
    });
  }
}
