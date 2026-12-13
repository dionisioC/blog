import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

// Calls the C library's strlen directly: no JNI, no C code, no build step.
void main() throws Throwable {
    Linker linker = Linker.nativeLinker();
    MethodHandle strlen = linker.downcallHandle(
            linker.defaultLookup().find("strlen").orElseThrow(),
            FunctionDescriptor.of(JAVA_LONG, ADDRESS));

    try (Arena arena = Arena.ofConfined()) {                  // frees the memory at the end
        MemorySegment text = arena.allocateFrom("Hello from C"); // a NUL-terminated C string
        long length = (long) strlen.invokeExact(text);
        IO.println("strlen says " + length);
    }
}
