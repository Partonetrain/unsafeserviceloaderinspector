package info.partonetrain.unsafeserviceloaderinspector;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import org.objectweb.asm.*;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class ServiceLoaderInspector extends ClassVisitor {

    private String sourceJar;
    private String className;
    private String sourceFile;

    public ServiceLoaderInspector(String sourceJar) {
        super(Opcodes.ASM9);
        this.sourceJar = sourceJar;
    }

    public static void init(){
        List<IModFileInfo> modFiles = ModList.get().getModFiles();
        for(IModFileInfo mod : modFiles){

            Path filePath = mod.getFile().getFilePath();
            String jarName = filePath.getFileName().toString();

            try (JarFile jar = new JarFile(filePath.toFile())) {
                Enumeration<JarEntry> entries = jar.entries();

                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();

                    if (entry.getName().endsWith(".class")) {
                        try (InputStream is = jar.getInputStream(entry)) {
                            ClassReader reader = new ClassReader(is);
                            reader.accept(new ServiceLoaderInspector(jarName), 0);
                        }
                    }
                }

            } catch (Exception e) {
                System.out.println("[ServiceLoaderInspector] Failed to scan: " + jarName);
                e.printStackTrace();
            }
        }
    }

    //Methods from here on are created with the assistance of ChatGPT on 4/18/2026
    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        this.className = name;
        super.visit(version, access, name, signature, superName, interfaces);
    }

    @Override
    public void visitSource(String source, String debug) {
        this.sourceFile = source;
        super.visitSource(source, debug);
    }

    @Override
    public MethodVisitor visitMethod(int access, String methodName, String methodDesc, String signature, String[] exceptions) {

        return new MethodVisitor(Opcodes.ASM9) {

            private int currentLine = -1;

            @Override
            public void visitLineNumber(int line, Label start) {
                currentLine = line;
                super.visitLineNumber(line, start);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {

                if (opcode == Opcodes.INVOKESTATIC
                        && owner.equals("java/util/ServiceLoader")
                        && name.equals("load")
                        && descriptor.equals("(Ljava/lang/Class;)Ljava/util/ServiceLoader;")) {

                    String fqcn = className.replace('/', '.');
                    String ownerFqcn = owner.replace('/', '.');

                    System.out.println(
                            "[ServiceLoaderInspector] Single-arg ServiceLoader#load call detected!!!\n" +
                                    "  Mod/JAR: " + sourceJar + "\n" +
                                    "  Class: " + fqcn + "\n" +
                                    "  Source: " + (sourceFile != null ? sourceFile : "Unknown") + "\n" +
                                    "  Method: " + methodName + methodDesc + "\n" +
                                    "  Line: " + (currentLine >= 0 ? currentLine : "Unknown") + "\n" +
                                    "  Invocation: " + ownerFqcn + "." + name + descriptor + "\n"
                    );
                }

                super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
            }
        };
    }
}