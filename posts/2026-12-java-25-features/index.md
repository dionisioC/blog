# Java 25 for Kotlin Developers: Every New Feature, With Code That Runs

Java 25 came out on 16 September 2025, and it's an LTS (long-term support) release: the one vendors
keep patching for years, and the natural next stop for teams on Java 21. If you write Kotlin all
day, it's easy to miss what changed in Java. It still matters to you: your Kotlin code runs on this
JVM, several of the new features are JVM options that speed up a Kotlin service without changing a
line, and "what's new in Java 25?" is a fair question in any JVM job interview.

Java 25 has 18 JEPs (JDK Enhancement Proposals, the documents OpenJDK uses to propose and track each
feature). This article goes through all of them in four groups: the language, the libraries, the JVM
and JFR (the JDK's built-in profiler). Most come with a program you can run, its real output, and
the Kotlin equivalent where there is one. If you're coming from Java 21, a section near the end
covers what Java 22, 23 and 24 finalized on the way.

---

## Before You Start

You need JDK 25. Any vendor's build works; the outputs below come from Eclipse Temurin 25.0.3 on
Linux:

```bash
java -version
```

```text
openjdk version "25.0.3" 2026-04-21 LTS
OpenJDK Runtime Environment Temurin-25.0.3+9 (build 25.0.3+9-LTS)
OpenJDK 64-Bit Server VM Temurin-25.0.3+9 (build 25.0.3+9-LTS, mixed mode, sharing)
```

Most examples are a single `.java` file you run with `java File.java`: the launcher compiles it in
memory and runs it, with no `javac` step and no build tool. Every example is in
[the companion folder](https://github.com/dionisioC/blog/tree/main/posts/2026-12-java-25-features/code),
and its `run-all.sh` runs all the Java ones except the one that needs the network.

Each feature has a status, and the status decides how you run it:

- **Final**: a permanent part of Java. Nothing to enable.
- **Preview**: complete, but it can still change before it's final. It needs `--enable-preview`, and
  the compiled code only runs on the exact release that compiled it.
- **Incubator**: an early API in a `jdk.incubator.*` module, added with `--add-modules`.
- **Experimental**: a JVM feature that may change or go away. It's off by default.

Both preview rules are strict. First, preview code needs `--enable-preview` twice: when you compile
it and when you run it. Compile a preview example with `javac` and run it without the flag:

```bash
javac --release 25 --enable-preview -d out PrimitivePatterns.java
java -cp out PrimitivePatterns
```

```text
Note: PrimitivePatterns.java uses preview features of Java SE 25.
Note: Recompile with -Xlint:preview for details.
Error: LinkageError occurred while loading main class PrimitivePatterns
    java.lang.UnsupportedClassVersionError: Preview features are not enabled for PrimitivePatterns (class file version 69.65535). Try running with '--enable-preview'
```

Class file version 69 is Java 25, and the minor version 65535 marks the file as preview code. Add
the flag before the class name (anything after the class name goes to the program as an argument),
and the same class runs:

```bash
java --enable-preview -cp out PrimitivePatterns
```

```text
42 fits in a byte: 42
1000 doesn't fit in a byte (a cast would give -24)
3.0 is a whole number 3
3.5 is a fraction 3.5
t1 reads exactly 21
t2 reads 21.7
debug on
```

Second, the flag only helps on the release that compiled the code. Here's the same class on Java 26,
with the flag:

```bash
docker run --rm -v "$PWD/out:/o:ro" eclipse-temurin:26-jdk-alpine java --enable-preview -cp /o PrimitivePatterns
```

```text
Error: LinkageError occurred while loading main class PrimitivePatterns
    java.lang.UnsupportedClassVersionError: PrimitivePatterns (class file version 69.65535) was compiled with preview features that are unsupported. This version of the Java Runtime only recognizes preview features for class file version 70.65535
```

Java 26 is class file version 70, and it only accepts preview code marked 70.65535. That's why
preview features don't belong in a library you publish: everyone who uses it would need your exact
Java release.

With the source launcher, which most examples below use, `java --enable-preview File.java` is all
you need. Because the launcher compiles the file again on every run, a preview example also runs on
a later release, as long as the preview hasn't changed in a way that breaks it. The section on later
releases shows which ones still run.

---

## Part 1: The Language

### Compact Source Files and Instance Main Methods (JEP 512, final)

A `.java` file can now hold methods and fields with no class around them, and `main` doesn't have to
be `public static void main(String[] args)` anymore. This is `Hello.java`, the whole file:

```java
void main() {
    IO.println("Hello from a compact source file");
}
```

```bash
java Hello.java
```

```text
Hello from a compact source file
```

Three things make this work:

- The compiler wraps the file in an implicit class: a `final` class named after the file, in the
  unnamed package (the default package of a file with no `package` line). No other class can refer
  to it by name, so it's for scripts, small tools and learning, not for code that other classes
  call.
- `java.lang.IO` is a new class with `println`, `print` and `readln`, so you don't need `System.out`
  or a `Scanner`.
- A compact source file imports every package of the `java.base` module (`java.util`, `java.io`,
  `java.time`, `java.nio.file` and the rest), as if it started with `import module java.base;`. The
  next section explains that line.

Fields and helper methods work as you'd expect, and `main` can still take the arguments.
`Greeter.java`:

```java
String greeting = "Hello";

void main(String[] args) {
    var names = args.length > 0 ? List.of(args) : List.of("world");
    for (String name : names) {
        IO.println(greet(name));
    }
}

String greet(String name) {
    return greeting + ", " + name + "!";
}
```

```bash
java Greeter.java
java Greeter.java Ada Linus
```

```text
Hello, world!
Hello, Ada!
Hello, Linus!
```

`List` works without an import because of `java.base`. `javap` (the JDK's class file disassembler)
shows the class the compiler generated:

```bash
javac -d out Greeter.java
javap -p -cp out Greeter
```

```text
Compiled from "Greeter.java"
final class Greeter {
  java.lang.String greeting;
  Greeter();
  void main(java.lang.String[]);
  java.lang.String greet(java.lang.String);
}
```

`main` is an instance method now. To start the program, the launcher picks `main(String[])` if there
is one, or else `main()` with no parameters, static or not. For an instance method it first creates
the object with the no-argument constructor. This works in ordinary classes too, so
`public class Plain { void main() { ... } }` is a valid program.

`IO.readln` prints a prompt and reads a line. `AskName.java`:

```java
void main() {
    String name = IO.readln("What's your name? ");
    IO.println("Nice to meet you, " + name);
}
```

```bash
echo Duke | java AskName.java
```

```text
What's your name? Nice to meet you, Duke
```

The prompt and the answer share a line because the input came from a pipe, not from a keyboard.

**In Kotlin:** you've had this for years. A top-level `fun main()` compiles to a static method of a
class named after the file (`HelloKt`), which is the same trick as Java's implicit class.
`IO.readln` even has the same name as Kotlin's `readln()`.

### Module Import Declarations (JEP 511, final)

`import module M;` imports every public class in every package that module `M` exports. It also
covers the packages of the modules that `M` passes on to its readers (its `requires transitive`
dependencies). One line replaces a block of package imports, and your own code doesn't have to be a
module (have a `module-info.java`) to use it. `ModuleImports.java`:

```java
import module java.base;      // java.util, java.time, java.util.stream, java.nio.file, ...
import module java.net.http;  // java.net.http.HttpClient and friends

public class ModuleImports {
    public static void main(String[] args) {
        List<String> modules = Stream.of("java.base", "java.net.http").toList();
        Duration timeout = Duration.ofSeconds(5);
        HttpClient client = HttpClient.newBuilder().connectTimeout(timeout).build();
        System.out.println(modules + " -> " + client.connectTimeout().orElseThrow());
    }
}
```

```bash
java ModuleImports.java
```

```text
[java.base, java.net.http] -> PT5S
```

The catch is name clashes. `java.base` has `java.util.List` and `java.desktop` has `java.awt.List`,
so importing both modules makes `List` ambiguous. `Ambiguous.java` fixes that with a single-type
import, which always wins over a module import:

```java
import module java.base;     // exports java.util, which has List
import module java.desktop;  // exports java.awt, which also has List
import java.util.List;       // delete this line to see the error

public class Ambiguous {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>();
        System.out.println(names);
    }
}
```

Delete the third line and compile:

```bash
javac -d out Ambiguous.java
```

```text
Ambiguous.java:6: error: reference to List is ambiguous
        List<String> names = new ArrayList<>();
        ^
  both class java.awt.List in java.awt and interface java.util.List in java.util match
1 error
```

The compiler only complains about names you actually use: `ArrayList` exists only in `java.util`, so
it's fine.

**In Kotlin:** there are no module imports, but there are default imports. Every Kotlin file gets
`kotlin.*`, `kotlin.collections.*`, `kotlin.io.*` and a few more without asking. A Java compact
source file getting `java.base` automatically is the same idea.

### Flexible Constructor Bodies (JEP 513, final)

A constructor can now run statements before `super(...)` or `this(...)`. That code, the
**prologue**, can check arguments, compute values and assign the class's own fields, as long as they
don't have an initializer. It can't use the object being built: no calling its methods and no
reading its fields.

Validating an argument before calling the superclass is the obvious use. The bigger one is an old
trap: a superclass constructor that calls a method the subclass overrides.
`FlexibleConstructors.java` shows both:

```java
public class FlexibleConstructors {

    static class Shape {
        Shape() {
            System.out.println("Shape() sees: " + describe());
        }

        String describe() {
            return "a shape";
        }
    }

    // Before Java 25: super() must be the first statement, so the field is still 0.0
    // when Shape's constructor calls the overridden describe().
    static class OldCircle extends Shape {
        private final double radius;

        OldCircle(double radius) {
            super();
            this.radius = radius;
        }

        @Override
        String describe() {
            return "a circle of radius " + radius;
        }
    }

    // Java 25: validate and assign fields first, then call super().
    static class Circle extends Shape {
        private final double radius;

        Circle(double radius) {
            if (radius <= 0) {
                throw new IllegalArgumentException("radius must be positive: " + radius);
            }
            this.radius = radius;
            super();
        }

        @Override
        String describe() {
            return "a circle of radius " + radius;
        }
    }

    public static void main(String[] args) {
        new OldCircle(2.0);
        new Circle(2.0);
        try {
            new Circle(-1);
        } catch (IllegalArgumentException e) {
            System.out.println("rejected before Shape() ran: " + e.getMessage());
        }
    }
}
```

```bash
java FlexibleConstructors.java
```

```text
Shape() sees: a circle of radius 0.0
Shape() sees: a circle of radius 2.0
rejected before Shape() ran: radius must be positive: -1.0
```

`OldCircle` sets `radius` after `super()`, so `Shape()` sees the default `0.0`, even though the
field is `final`. `Circle` assigns it first, so the superclass sees the real value, and a bad radius
is rejected before any superclass code runs.

The compiler enforces the "don't use the object yet" rule. This constructor assigns a field, which
is fine, and then calls a method, which isn't:

```java
class Shape {
    String describe() { return "a shape"; }
}

class Circle extends Shape {
    private final double radius;

    Circle(double radius) {
        this.radius = radius;              // OK: assigning a field of this class
        System.out.println(describe());    // not OK: calls a method on the object being built
        super();
    }
}
```

That's `Early.java` in the companion folder, and it doesn't compile, on purpose:

```bash
javac -d out Early.java
```

```text
Early.java:10: error: cannot reference describe() before supertype constructor has been called
        System.out.println(describe());    // not OK: calls a method on the object being built
                           ^
1 error
```

Assigning a field that has an initializer, such as `private int count = 1;`, fails the same way:
`cannot assign initialized field 'count' before supertype constructor has been called`.

**In Kotlin:** Kotlin has the same trap, and no prologue to get around it. Properties are
initialized after the superclass constructor returns, so an `open` function called from the
superclass sees them unset. A non-null `String` is `null` at that point:

```kotlin
open class Shape {
    init {
        println("Shape() sees: " + describe())
    }

    open fun describe(): String = "a shape"
}

class Circle(private val radius: Double) : Shape() {
    override fun describe() = "a circle of radius $radius"
}

class Label(private val text: String) : Shape() {
    override fun describe() = "a label of ${text.length} chars"
}

fun main() {
    Circle(2.0)
    try {
        Label("hello")
    } catch (e: NullPointerException) {
        println("Label: NullPointerException, text is still null")
    }
}
```

```text
Shape() sees: a circle of radius 0.0
Label: NullPointerException, text is still null
```

That's Kotlin 2.5.0, and the file is `ConstructorTrap.kt` in the companion folder. You can compute
the arguments you pass to the superclass constructor in the class header, but you can't set your own
properties before it runs. The Kotlin fix is the old Java one: don't call open functions from a
constructor.

### Primitive Types in Patterns, instanceof and switch (JEP 507, third preview)

Patterns (the `instanceof Type name` and `case Type name` checks, and record patterns such as
`case Point(var x, var y)` that take a record apart, all added between Java 16 and 21) now work with
primitive types such as `int`, `byte`, `double` and `boolean`. A primitive pattern matches only when
the value converts without losing information, so `value instanceof byte b` asks "does this fit in a
byte?". `switch` also accepts `long`, `float`, `double` and `boolean` values now.
`PrimitivePatterns.java`:

```java
record Reading(String sensor, double value) {}

void main() {
    // instanceof with a primitive type: true only when the value fits without loss
    for (int value : new int[] {42, 1000}) {
        if (value instanceof byte b) {
            IO.println(value + " fits in a byte: " + b);
        } else {
            IO.println(value + " doesn't fit in a byte (a cast would give " + (byte) value + ")");
        }
    }

    // switch on a double, with a primitive pattern that only matches exact values
    for (double d : new double[] {3.0, 3.5}) {
        String kind = switch (d) {
            case int i -> "whole number " + i;
            case double x -> "fraction " + x;
        };
        IO.println(d + " is a " + kind);
    }

    // primitive patterns inside a record pattern
    for (Reading r : List.of(new Reading("t1", 21.0), new Reading("t2", 21.7))) {
        String text = switch (r) {
            case Reading(String s, int whole) -> s + " reads exactly " + whole;
            case Reading(String s, double v) -> s + " reads " + v;
        };
        IO.println(text);
    }

    // switch on a boolean
    boolean debug = true;
    IO.println(switch (debug) {
        case true -> "debug on";
        case false -> "debug off";
    });
}
```

Without `--enable-preview` the compiler stops at the first primitive pattern:

```bash
java PrimitivePatterns.java
```

```text
PrimitivePatterns.java:6: error: primitive patterns are a preview feature and are disabled by default.
        if (value instanceof byte b) {
            ^
  (use --enable-preview to enable primitive patterns)
1 error
error: compilation failed
```

With it:

```bash
java --enable-preview PrimitivePatterns.java
```

```text
42 fits in a byte: 42
1000 doesn't fit in a byte (a cast would give -24)
3.0 is a whole number 3
3.5 is a fraction 3.5
t1 reads exactly 21
t2 reads 21.7
debug on
```

The cast gives `-24` because `(byte) 1000` keeps the low 8 bits without telling you. The pattern
refuses instead. The same check works on the `double` component of a record:
`Reading(String s, int whole)` matches only when the reading is a whole number.

**In Kotlin:** `when` has nothing like this. You'd write
`if (value in Byte.MIN_VALUE..Byte.MAX_VALUE)` yourself, and `value.toByte()` truncates exactly like
Java's cast.

---

## Part 2: The Libraries

### Scoped Values (JEP 506, final)

A `ScopedValue` passes a value to every method that a block of code calls, without adding a
parameter to each of them. It replaces `ThreadLocal` for its most common job, request context: a
request ID, the logged-in user, a tenant. The value is bound while `run` or `call` executes and
disappears afterward. Code inside can't change it, only rebind it for a nested block.
`ScopedValues.java`:

```java
static final ScopedValue<String> REQUEST_ID = ScopedValue.newInstance();

void main() throws Exception {
    ScopedValue.where(REQUEST_ID, "req-42").run(() -> handle());

    String result = ScopedValue.where(REQUEST_ID, "req-43").call(() -> loadOrder());
    IO.println("call() returned " + result);

    IO.println("outside any scope, bound? " + REQUEST_ID.isBound());
    IO.println("orElse gives " + REQUEST_ID.orElse("no-request"));
}

void handle() {
    log("handling the request");
    ScopedValue.where(REQUEST_ID, "req-42/retry").run(() -> log("rebound for a nested call"));
    log("back to the outer binding");
}

String loadOrder() {
    log("loading the order");
    return "order-7";
}

void log(String message) {
    IO.println("[" + REQUEST_ID.get() + "] " + message);
}
```

```bash
java ScopedValues.java
```

```text
[req-42] handling the request
[req-42/retry] rebound for a nested call
[req-42] back to the outer binding
[req-43] loading the order
call() returned order-7
outside any scope, bound? false
orElse gives no-request
```

Calling `get()` outside a binding throws `NoSuchElementException: ScopedValue not bound`.

Why not keep using `ThreadLocal`? Anyone can `set` a `ThreadLocal` anywhere, and its value stays
until someone calls `remove()`, which is how request data leaks from one request to the next on a
thread pool. A scoped value can't outlive its block. And when you fork subtasks with a
`StructuredTaskScope` (next section), they inherit the parent's scoped values cheaply: the bindings
can't change, so there's nothing to copy. That matters when a request fans out into thousands of
virtual threads (the lightweight threads, managed by the JVM instead of the OS, that became final in
Java 21).

**In Kotlin:** coroutines solve the same problem with the `CoroutineContext`. You add an element
with `withContext(...)`, and every suspend function below it can read it. A scoped value is that
idea for plain threads.

### Structured Concurrency (JEP 505, fifth preview)

`StructuredTaskScope` runs subtasks in parallel, on virtual threads by default, and treats them as
one unit of work. The scope can't finish before its subtasks do, and when one fails, the others are
canceled. A `Joiner` decides what "done" means: all subtasks succeeded, the first one succeeded, or
all of them finished whatever the outcome.

This fifth preview replaced the API of the earlier ones. Code using
`new StructuredTaskScope.ShutdownOnFailure()`, which plenty of articles still show, doesn't compile
on Java 25: that class is gone. `StructuredConcurrency.java` shows the four common cases:

```java
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.StructuredTaskScope.Joiner;
import java.util.concurrent.StructuredTaskScope.Subtask;

void main() throws InterruptedException {
    // 1. Fork two subtasks, wait for both.
    try (var scope = StructuredTaskScope.open()) {
        Subtask<String> user = scope.fork(() -> slow("user Ada", 100));
        Subtask<Integer> orders = scope.fork(() -> slow(3, 150));
        scope.join();
        IO.println("1. " + user.get() + " has " + orders.get() + " orders");
    }

    // 2. One subtask fails: the scope cancels the other one and join() throws.
    try (var scope = StructuredTaskScope.open()) {
        scope.fork(() -> slow("user Ada", 2_000));
        scope.fork(() -> fail("orders service is down", 100));
        scope.join();
    } catch (StructuredTaskScope.FailedException e) {
        IO.println("2. failed: " + e.getCause().getMessage());
    }

    // 3. Race two mirrors, keep the first success, cancel the loser.
    String winner;
    try (var scope = StructuredTaskScope.open(Joiner.<String>anySuccessfulResultOrThrow())) {
        scope.fork(() -> slow("mirror-eu", 300));
        scope.fork(() -> slow("mirror-us", 100));
        winner = scope.join();
    }
    IO.println("3. winner: " + winner);

    // 4. A deadline for the whole scope.
    try (var scope = StructuredTaskScope.open(Joiner.<String>awaitAll(),
            cfg -> cfg.withTimeout(Duration.ofMillis(200)))) {
        scope.fork(() -> slow("report", 5_000));
        scope.join();
    } catch (StructuredTaskScope.TimeoutException e) {
        IO.println("4. timed out after 200 ms");
    }
}

<T> T slow(T value, long millis) throws InterruptedException {
    try {
        Thread.sleep(millis);
        return value;
    } catch (InterruptedException e) {
        IO.println("   canceled: " + value);
        throw e;
    }
}

<T> T fail(String message, long millis) throws InterruptedException {
    Thread.sleep(millis);
    throw new IllegalStateException(message);
}
```

```bash
java --enable-preview StructuredConcurrency.java
```

```text
1. user Ada has 3 orders
   canceled: user Ada
2. failed: orders service is down
   canceled: mirror-eu
3. winner: mirror-us
   canceled: report
4. timed out after 200 ms
```

Look at the order of the lines: every `canceled` comes before the result of its scope. Canceling
interrupts the subtask's thread, and closing the scope (the end of the `try`) waits until every
subtask has stopped. Cases 2, 3 and 4 print their result after the `try`, so by then nothing from
that scope is still running. That guarantee is what "structured" means. `join()` alone doesn't give
it: it returns as soon as the scope is canceled, without waiting for the loser to stop, which is why
case 3 keeps the winner in a variable and prints it after the block.

`open()` with no arguments waits for all subtasks and throws `FailedException` if any of them fails.
The other joiners are factory methods on `Joiner`: `allSuccessfulOrThrow()` (returns a stream of the
subtasks), `anySuccessfulResultOrThrow()` (returns the first result), `awaitAll()` (never throws for
a subtask's failure) and `allUntil(predicate)` (stops when the predicate says so).

**In Kotlin:** this is `coroutineScope { }`. Case 1 is two `async` blocks and two `await()` calls,
case 2 is how a failing child cancels its siblings, and case 4 is `withTimeout`. Case 3 is close to
`select` over the two `async` results, with two differences: `select` takes the first child to
finish even if it failed, and the loser keeps running until you cancel it.
`anySuccessfulResultOrThrow()` ignores failed subtasks unless all of them fail, and cancels the
loser for you. The Java version uses threads instead of suspend functions, so it also works with
blocking code and libraries that know nothing about coroutines.

### Stable Values (JEP 502, preview)

A `StableValue` holds a value that is set at most once and then never changes. It gives you lazy
initialization without hand-written double-checked locking (checking a field, taking a lock, then
checking again), and something a lazy field never got: when a stable value sits in a `static final`
field, the JIT compiler (the part of the JVM that compiles hot code to machine code while the
program runs) can treat its content as a constant. `StableValues.java`:

```java
import java.util.function.Supplier;

class Settings {
    // Like Kotlin's `by lazy`: computed on first use, at most once, then a constant.
    static final Supplier<Map<String, String>> CONFIG = StableValue.supplier(() -> {
        IO.println("   loading config (runs once)");
        return Map.of("currency", "EUR", "region", "eu-west-1");
    });

    // A list whose elements are each computed on first access.
    static final List<String> SQUARES = StableValue.list(5, i -> {
        IO.println("   computing square of " + i);
        return i + "² = " + (i * i);
    });
}

void main() throws InterruptedException {
    IO.println("started, nothing loaded yet");

    // Eight threads race for the config: the supplier still runs exactly once.
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
        for (int i = 0; i < 8; i++) {
            executor.submit(() -> Settings.CONFIG.get().get("currency"));
        }
    }
    IO.println("currency = " + Settings.CONFIG.get().get("currency"));

    IO.println(Settings.SQUARES.get(3));
    IO.println(Settings.SQUARES.get(3));

    // The low-level form: a holder you set yourself, once.
    StableValue<String> owner = StableValue.of();
    IO.println("set? " + owner.isSet());
    owner.trySet("Ada");
    IO.println("second trySet accepted? " + owner.trySet("Linus"));
    IO.println("owner = " + owner.orElseThrow());
}
```

```bash
java --enable-preview StableValues.java
```

```text
started, nothing loaded yet
   loading config (runs once)
currency = EUR
   computing square of 3
3² = 9
3² = 9
set? false
second trySet accepted? false
owner = Ada
```

Eight threads asked for the config at the same time and it loaded once. The list computed only
element 3, the one that was read. Besides `supplier` and `list` there are `function`, `intFunction`
and `map`, plus the low-level `StableValue.of()` with `orElseSet`, `trySet` and `orElseThrow`.

**In Kotlin:** this is `by lazy { }`, which is also thread-safe by default. The difference is what
the JIT can do with it: a `lazy` delegate is an ordinary object that compiled code reads every time,
while a stable value in a `static final` field can be folded into the compiled code as a constant.
Java 26 renamed the feature, as the section on later releases explains.

### Key Derivation Function API (JEP 510, final)

A KDF (key derivation function) turns key material, such as the shared secret from a key exchange,
into keys of the right size for a cipher. Java 25 makes `javax.crypto.KDF` final (it was a preview
in Java 24), with HKDF: the KDF defined in RFC 5869 (one of the Request for Comments documents that
define internet standards) and built on HMAC (a hash keyed with a secret). TLS 1.3 (Transport Layer
Security, the protocol under HTTPS) derives its session keys with it. Before, you needed Bouncy
Castle (the popular third-party crypto library) or your own HMAC code.

HKDF has two steps. **Extract** mixes the input key material (IKM) with a salt into a fixed-size
key. **Expand** stretches that key into as many bytes as you ask for, tied to an `info` label, so
different uses of the same secret get different keys. `Hkdf.java` checks the API against the first
test case of [RFC 5869, Appendix A](https://www.rfc-editor.org/rfc/rfc5869.html#appendix-A):

```java
import javax.crypto.KDF;
import javax.crypto.SecretKey;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.SecretKeySpec;

// Inputs and expected output are Test Case 1 of RFC 5869, Appendix A.1.
void main() throws Exception {
    HexFormat hex = HexFormat.of();
    byte[] ikm = hex.parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b");
    byte[] salt = hex.parseHex("000102030405060708090a0b0c");
    byte[] info = hex.parseHex("f0f1f2f3f4f5f6f7f8f9");

    KDF hkdf = KDF.getInstance("HKDF-SHA256");
    var params = HKDFParameterSpec.ofExtract()
            .addIKM(new SecretKeySpec(ikm, "Generic"))
            .addSalt(salt)
            .thenExpand(info, 42);

    byte[] okm = hkdf.deriveData(params);
    IO.println("OKM = " + hex.formatHex(okm));

    // The usual job: turn a shared secret into a key for a cipher.
    SecretKey aesKey = hkdf.deriveKey("AES", HKDFParameterSpec.ofExtract()
            .addIKM(new SecretKeySpec(ikm, "Generic"))
            .addSalt(salt)
            .thenExpand("orders-v1".getBytes(), 32));
    IO.println(aesKey.getAlgorithm() + " key, " + aesKey.getEncoded().length * 8 + " bits");
}
```

```bash
java Hkdf.java
```

```text
OKM = 3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865
AES key, 256 bits
```

The OKM (output key material) is byte for byte the one the RFC lists. `deriveData` returns raw
bytes, and `deriveKey` returns a `SecretKey` ready for `Cipher.init`.

### PEM Encodings of Cryptographic Objects (JEP 470, preview)

PEM is the text format between `-----BEGIN PUBLIC KEY-----` and `-----END PUBLIC KEY-----`: Base64
of DER (the binary encoding of keys and certificates), wrapped in header lines. It's how keys and
certificates travel in config files, Kubernetes secrets and environment variables. Java could always
read PEM certificates through `CertificateFactory`, but it had no API for keys: you stripped the
header lines yourself, Base64-decoded the rest and fed the bytes to a `KeyFactory` with the right
spec class. `PEMEncoder` and `PEMDecoder` handle keys, certificates and CRLs (certificate revocation
lists) in both directions, in one call. `Pem.java`:

```java
void main() throws Exception {
    KeyPair pair = KeyPairGenerator.getInstance("EC").generateKeyPair();

    // Encode: any key, certificate or CRL becomes PEM text in one call.
    String publicPem = PEMEncoder.of().encodeToString(pair.getPublic());
    IO.print(publicPem);

    // Decode: ask for the type you expect and get it back, no KeyFactory dance.
    PublicKey decoded = PEMDecoder.of().decode(publicPem, PublicKey.class);
    IO.println("round trip equal? " + decoded.equals(pair.getPublic()));

    // Private keys can be written encrypted with a password.
    char[] password = "correct horse battery staple".toCharArray();
    String privatePem = PEMEncoder.of().withEncryption(password).encodeToString(pair.getPrivate());
    IO.println(privatePem.lines().findFirst().orElseThrow());
    Files.writeString(Path.of("private.pem"), privatePem);  // for the openssl check

    PrivateKey back = PEMDecoder.of().withDecryption(password).decode(privatePem, PrivateKey.class);
    IO.println("private key decrypted: " + back.getAlgorithm());
}
```

```bash
java --enable-preview Pem.java
```

```text
-----BEGIN PUBLIC KEY-----
MHYwEAYHKoZIzj0CAQYFK4EEACIDYgAEKGC9MbMS1qCPeYmZvFZ0a/kQteBPAEMc
xpHN2Q1pBZC0IV6BoQqm6LrHFPokxB8lh4uTXgsPeSm5zf33LVrdiZhT+VAB6goX
/SmiqvvXNh+H3idprYVfwe3GoDktq0ry
-----END PUBLIC KEY-----
round trip equal? true
-----BEGIN ENCRYPTED PRIVATE KEY-----
private key decrypted: EC
```

The key is new on every run, so your Base64 will differ. The encrypted private key is standard
PKCS#8 (the usual container format for private keys), so OpenSSL reads the file the program wrote:

```bash
openssl pkey -in private.pem -passin pass:'correct horse battery staple' -noout -text | head -1
```

```text
Private-Key: (384 bit)
```

P-384, a 384-bit curve, is what `KeyPairGenerator.getInstance("EC")` picks by default. The password
sits in the source only to keep the demo short; real code reads it from a secret store.

### Vector API (JEP 508, tenth incubator)

The Vector API is for SIMD (single instruction, multiple data: CPU instructions that apply one
operation to 4, 8 or 16 numbers at once). The JIT turns each vector operation into the matching
instruction for the CPU it runs on, from instruction sets such as AVX on x64 or NEON on ARM. It has
been incubating since Java 16, and it will keep incubating until features from Project Valhalla,
such as value classes (objects without identity, which the JVM can store as plain values), are
available as previews. `Vectors.java`:

```java
import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorSpecies;

public class Vectors {
    static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_PREFERRED;

    // c[i] = a[i] * a[i] + b[i] * b[i], several lanes per CPU instruction
    static void sumOfSquares(float[] a, float[] b, float[] c) {
        int i = 0;
        for (; i < SPECIES.loopBound(a.length); i += SPECIES.length()) {
            var va = FloatVector.fromArray(SPECIES, a, i);
            var vb = FloatVector.fromArray(SPECIES, b, i);
            va.mul(va).add(vb.mul(vb)).intoArray(c, i);
        }
        for (; i < a.length; i++) { // the tail that doesn't fill a whole vector
            c[i] = a[i] * a[i] + b[i] * b[i];
        }
    }

    public static void main(String[] args) {
        float[] a = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
        float[] b = {10, 9, 8, 7, 6, 5, 4, 3, 2, 1};
        float[] c = new float[a.length];
        sumOfSquares(a, b, c);
        System.out.println(SPECIES);
        System.out.println(java.util.Arrays.toString(c));
    }
}
```

```bash
java --add-modules jdk.incubator.vector Vectors.java
```

```text
WARNING: Using incubator modules: jdk.incubator.vector
Species[float, 8, S_256_BIT]
[101.0, 85.0, 73.0, 65.0, 61.0, 61.0, 65.0, 73.0, 85.0, 101.0]
```

A species is a vector shape: the element type and how many elements (lanes) one vector holds.
`SPECIES_PREFERRED` is the widest shape the CPU handles well. On this Intel i7-6800K (AVX2) that's
256 bits, 8 floats at a time, so the first loop handles 8 elements in one pass and the tail loop
does the last 2. You'll rarely write this yourself. It's for libraries that crunch numbers: machine
learning inference, image processing, hashing.

---

## Part 3: The JVM

Everything in this part applies to a Kotlin service as it is: these are changes inside the JVM and
options on the `java` command, not changes to your code.

### Compact Object Headers (JEP 519, final)

Every Java object starts with a header for the JVM's own use. On a 64-bit JVM that's an 8-byte
**mark word** (hash code, lock state, and GC age: how many garbage collections the object has
survived) and a 4-byte compressed **class pointer** (a reference to the object's class): 12 bytes.
Compact headers fit both into 8 bytes. The JVM pads every object to a multiple of 8 bytes, so the
saving per object varies; the `java` man page puts it at 4 bytes per object on average.

`Headers.java` fills an array with a million two-`int` records and asks the JVM for its class
histogram, the same table `jcmd <pid> GC.class_histogram` prints (`jcmd` is the JDK's tool for
sending diagnostic commands to a running JVM):

```java
import java.lang.management.ManagementFactory;
import javax.management.ObjectName;

public class Headers {
    record Point(int x, int y) {}

    public static void main(String[] args) throws Exception {
        Point[] points = new Point[1_000_000];
        for (int i = 0; i < points.length; i++) {
            points[i] = new Point(i, -i);
        }

        // Same data as `jcmd <pid> GC.class_histogram`, asked from inside the JVM
        String histogram = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                new ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram", new Object[] {null}, new String[] {String[].class.getName()});

        histogram.lines()
                .filter(line -> line.endsWith("Headers$Point"))
                .forEach(line -> {
                    String[] f = line.trim().split("\\s+");
                    long instances = Long.parseLong(f[1]), bytes = Long.parseLong(f[2]);
                    System.out.printf("%,d points use %,d bytes: %d bytes each%n",
                            instances, bytes, bytes / instances);
                });
        java.lang.ref.Reference.reachabilityFence(points); // keep the points alive until here
    }
}
```

```bash
java Headers.java
java -XX:+UseCompactObjectHeaders Headers.java
```

```text
1,000,000 points use 24,000,000 bytes: 24 bytes each
1,000,000 points use 16,000,000 bytes: 16 bytes each
```

A `Point` holds 8 bytes of fields. With the classic header that's 12 + 8 = 20 bytes, padded to 24.
With the compact header it's 8 + 8 = 16, a third less. Small objects like this are what most heaps
are full of: boxed numbers, strings, map entries, Kotlin `data class`es.

Java 24 shipped compact headers as experimental, behind `-XX:+UnlockExperimentalVMOptions`. In 25
they're a supported feature, but still off by default; the man page says they're expected to become
the default in a future release. Turn them on in a test environment and compare memory and latency.

### Generational Shenandoah (JEP 521, final)

Shenandoah is one of the low-pause GCs (garbage collectors) in HotSpot, the JVM in OpenJDK builds
such as Temurin. It does most of its work while your threads keep running, so its pauses don't grow
with the heap. Its new generational mode splits the heap into a young and an old generation, so it
can collect short-lived objects, which is most objects, without scanning the whole heap. Java 24
shipped this mode as experimental; in 25 it's supported and needs no unlock flag. The default mode
is still the single-generation one:

```bash
java -XX:+UseShenandoahGC -XX:ShenandoahGCMode=generational -Xlog:gc+init -version 2>&1 | grep 'Mode:'
java -XX:+UseShenandoahGC -Xlog:gc+init -version 2>&1 | grep 'Mode:'
```

```text
[0.040s][info][gc,init] Mode: Generational
[0.005s][info][gc,init] Mode: Snapshot-At-The-Beginning (SATB)
```

ZGC, HotSpot's other low-pause collector, went generational-only in Java 24, so both now have a
generational mode. Not every vendor builds Shenandoah into its JDK, so run the first command on your
JDK before you plan around it.

### AOT Cache: Command-Line Ergonomics (JEP 514) and Method Profiling (JEP 515), final

Startup is the JVM's weak spot. Every run loads, parses and links the application's classes again,
and the JIT starts from nothing, learning again which methods are hot. The JVM already avoids part
of this for the JDK's own classes: the `sharing` in the `java -version` output is CDS (class data
sharing), a file of pre-parsed JDK classes. AppCDS (application class data sharing) has done the
same for your own classes since Java 10. Java 24 (JEP 483) went a step further with the **AOT
cache** (ahead-of-time: work done before the application runs). You run the application once as a
training run, and the JVM saves the classes the application used into a file, not just parsed, as
AppCDS does, but already loaded and linked. Later runs map that file into memory. Java 25 makes two
changes:

- **JEP 514** turns the two training commands into one.
- **JEP 515** also stores method profiles in the cache: which methods ran often and which branches
  they took, the data the JIT uses to decide what to compile. In production the JIT can compile the
  hot methods right away instead of waiting to collect the same profile again.

The demo application is `aot/App.java` in the companion folder, a small program that uses streams,
regular expressions, `java.time`, `HttpClient` and logging the way a service does at startup. The
cache only takes classes from JAR files (with a class directory on the classpath, the JVM refuses to
build it), so package it first, from the `code` folder:

```bash
cd aot
javac -d classes App.java
jar --create --file app.jar --main-class App -C classes .
```

The training run is the normal command plus `-XX:AOTCacheOutput`:

```bash
java -XX:AOTCacheOutput=app.aot -jar app.jar
```

```text
totals {linus=12.5, ada=131.99}, latest order ORD-0003 on 20 Nov 2026
Temporary AOTConfiguration recorded: app.aot.config
Launching child process ~/.sdkman/candidates/java/25.0.3-tem/bin/java to assemble AOT cache app.aot using configuration app.aot.config
Picked up JAVA_TOOL_OPTIONS: -Djava.class.path=app.jar -XX:AOTCacheOutput=app.aot -XX:AOTConfiguration=app.aot.config -XX:AOTMode=create
Reading AOTConfiguration app.aot.config and writing AOTCache app.aot
AOTCache creation is complete: app.aot 21815296 bytes
Removed temporary AOT configuration file app.aot.config
```

The real output also has some `[warning][aot] Skipping jdk/internal/event/...` lines about JFR event
classes the cache leaves out. They're harmless, and `-Xlog:aot=error` hides them. The application
runs first, then a second JVM assembles the 22 MB cache. In Java 24 those were two separate
commands, and they still work:

```bash
java -XX:AOTMode=record -XX:AOTConfiguration=app.aotconfig -jar app.jar
java -XX:AOTMode=create -XX:AOTConfiguration=app.aotconfig -XX:AOTCache=app.aot -jar app.jar
```

In production, point the JVM at the cache:

```bash
java -XX:AOTCache=app.aot -jar app.jar
```

```text
totals {linus=12.5, ada=131.99}, latest order ORD-0003 on 20 Nov 2026
```

The output is the same; only the start is faster. `aot/measure.sh` averages 20 runs without the
cache and 20 with it:

```bash
./measure.sh
```

```text
without cache: 598 ms
with cache:    478 ms
```

That's 20% faster startup on this machine, without changing the code. A diagnostic option lists what
the cache holds, including the method profiles. Each profiled method has an `mdo` (MethodData
object, the profile the JIT reads):

```bash
java -XX:+UnlockDiagnosticVMOptions -XX:+AOTPrintTrainingInfo -XX:AOTCache=app.aot -jar app.jar | grep -m2 'mdo=0x'
java -XX:+UnlockDiagnosticVMOptions -XX:+AOTPrintTrainingInfo -XX:AOTCache=app.aot -jar app.jar | grep -c 'mdo=0x'
```

```text
   4: 0x945fe5e0 M java/lang/Class.privateGetDeclaredConstructors(Z)[Ljava/lang/reflect/Constructor; LM8 mc=0x945fe910 mdo=0x945fe698
   6: 0x94631e10 M java/lang/invoke/MethodType.isAllObject([Ljava/lang/Class;I)Z LM8 mc=0x94632080 mdo=0x94631ec8
840
```

That's 840 methods that reach production with their profile already collected. The exact number
changes from one training run to the next, because it depends on timing.

A cache belongs to one application classpath, one JDK release and one OS and CPU, and some JVM
options have to match too. With a mismatch, the default mode warns and carries on without the cache:

```bash
java -XX:AOTCache=app.aot -XX:+UseCompactObjectHeaders -jar app.jar
```

```text
[0.005s][warning][aot] Unable to use AOT cache.
[                    ] The AOT cache's UseCompactObjectHeaders setting (disabled) does not equal the current UseCompactObjectHeaders setting (enabled).
[0.005s][error  ][aot] An error has occurred while processing the AOT cache. Run with -Xlog:aot for details.
[0.005s][error  ][aot] Loading static archive failed.
[0.005s][error  ][aot] Unable to map shared spaces
totals {linus=12.5, ada=131.99}, latest order ORD-0003 on 20 Nov 2026
```

Add `-XX:AOTMode=on` when you'd rather fail fast: the same command then stops with
`Unable to use AOT cache.` and exit code 1, which is handy in a CI (continuous integration) check.

Because the cache has to match the JDK that runs it, the natural place to build it is the container
image. `aot/Dockerfile`:

```dockerfile
# Build app.jar first (see the code README). The cache must be built by the same JDK
# that runs it, so the training run happens inside the image.
FROM eclipse-temurin:25.0.5.1_2-jre-alpine
WORKDIR /app
COPY app.jar .
RUN java -XX:AOTCacheOutput=app.aot -Xlog:aot=error -jar app.jar
ENTRYPOINT ["java", "-XX:AOTCache=app.aot", "-jar", "app.jar"]
```

```bash
docker build -q -t java25-aot-demo .
docker run --rm --entrypoint java java25-aot-demo -XX:AOTCache=app.aot -Xlog:aot -jar app.jar 2>&1 | grep -m2 -E 'Opened|Using AOT'
```

```text
sha256:7beac9a99d80aa4c9a603100af71580c3adea3198201d2a079d12df5726bbd56
[0.004s][info][aot] Opened AOT cache app.aot.
[0.008s][info][aot] Using AOT-linked classes: true (static archive: has aot-linked classes)
```

A real service doesn't exit after one run like `App` does, so its training run needs a way to
exercise the usual code paths and then stop, for example a flag that runs a scripted workload and
exits.

### Remove the 32-bit x86 Port (JEP 503)

Java 24 removed the 32-bit Windows x86 port and deprecated the rest; Java 25 deletes the 32-bit x86
code entirely. If something of yours still needs a 32-bit x86 JVM, Java 21 is the last LTS that has
one.

---

## Part 4: JFR

JFR (JDK Flight Recorder) records events inside the JVM, such as method samples, GC pauses and lock
waits, with low enough overhead to leave on in production. You start it with
`-XX:StartFlightRecording` and read the `.jfr` file with the `jfr` tool or JDK Mission Control. The
two JFR changes you can try both use the same small program, `jfr/Checkout.java`, which is slow in
two different ways:

```java
import java.security.MessageDigest;
import java.util.HexFormat;

// Two kinds of slow: signReceipt burns CPU, lookupPrice waits on a (fake) remote call.
public class Checkout {
    public static void main(String[] args) throws Exception {
        String receipt = "";
        for (int order = 1; order <= 40; order++) {
            long price = lookupPrice("sku-" + order);
            receipt = signReceipt("order-" + order + ":" + price + ":" + receipt);
        }
        System.out.println("last signature " + receipt.substring(0, 16));
    }

    static long lookupPrice(String sku) throws InterruptedException {
        Thread.sleep(25); // waiting, not computing
        return 1000 + sku.length();
    }

    static String signReceipt(String text) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] digest = text.getBytes();
        for (int i = 0; i < 20_000; i++) {
            digest = sha.digest(digest);
        }
        return HexFormat.of().formatHex(digest);
    }
}
```

From the `code` folder:

```bash
cd jfr
javac -d classes Checkout.java
```

### CPU-Time Profiling (JEP 509, experimental, Linux only)

JFR's usual sampler (the `jdk.ExecutionSample` event) wakes up at fixed intervals of wall-clock time
and records what Java code the running threads are executing. It can't tell how much CPU each thread
used. The new `jdk.CPUTimeSample` event uses Linux's per-thread CPU timers instead: a thread is
sampled after it uses a set amount of CPU time, including time in native code. The profile ends up
proportional to the CPU each method really used. The event is off by default, and it only works on
Linux; on other systems JFR prints a warning that it isn't supported.

The `throttle` setting takes either a rate cap such as `500/s` (the `default.jfc` value) or a CPU
period: `1ms` below means one sample per millisecond of CPU a thread uses.

```bash
java '-XX:StartFlightRecording=jdk.CPUTimeSample#enabled=true,jdk.CPUTimeSample#throttle=1ms,filename=cpu.jfr' \
  -Xlog:jfr+startup=off -cp classes Checkout
jfr view --width 110 cpu-time-hot-methods cpu.jfr | head -9
```

```text
last signature 47f8f51fd9ca81e5

                   Java Methods that Execute the Most from CPU Time Sampler (Experimental)

Method                                                                                        Samples Percent
--------------------------------------------------------------------------------------------- ------- -------
sun.security.provider.ByteArrayAccess.i2bBig(int[], int, byte[], int, int)                        404  69.42%
sun.security.provider.DigestBase.engineDigest(byte[], int, int)                                    52   8.93%
java.util.Arrays.fill(int[], int)                                                                  38   6.53%
sun.security.provider.SHA2.implCompress0(byte[], int)                                              33   5.67%
```

The view lists the method at the top of each sampled stack, so you see the SHA-256 internals that
`signReceipt` calls. `lookupPrice` doesn't appear at all: a sleeping thread uses no CPU. That's
correct for a CPU profile, and it's also half the story.

### Method Timing and Tracing (JEP 520, final)

JFR can now add timing code to the methods you choose, with no agent and no change to your code.
`jdk.MethodTiming` counts calls and records their minimum, average and maximum duration.
`jdk.MethodTrace` records every call with its duration and stack trace. A filter picks the methods:
a class (`com.example.Foo`), a method (`java.lang.HashMap::resize`), an annotation
(`@jakarta.ws.rs.GET`), `::<clinit>` for static initializers or `<init>` for constructors, with `;`
between several. Here's the method the CPU profile couldn't see:

```bash
java '-XX:StartFlightRecording=method-timing=Checkout::lookupPrice,filename=timing.jfr' \
  -Xlog:jfr+startup=off -cp classes Checkout
jfr view method-timing timing.jfr
```

```text
last signature 47f8f51fd9ca81e5

                                 Method Timing

Timed Method                 Invocations Minimum Time Average Time Maximum Time
---------------------------- ----------- ------------ ------------ ------------
Checkout.lookupPrice(String)          40 25.100000 ms 25.100000 ms 25.300000 ms
```

40 calls at 25 ms each is a full second of a user waiting, invisible to the CPU profiler. Tracing
gives one event per call:

```bash
java '-XX:StartFlightRecording=method-trace=Checkout::lookupPrice,filename=trace.jfr' \
  -Xlog:jfr+startup=off -cp classes Checkout
jfr print --events jdk.MethodTrace trace.jfr | head -9
```

```text
last signature 47f8f51fd9ca81e5
jdk.MethodTrace {
  startTime = 11:53:47.422 (2026-11-28)
  duration = 25.3 ms
  method = Checkout.lookupPrice(String)
  eventThread = "main" (javaThreadId = 3)
  stackTrace = [
    Checkout.main(String[]) line: 9
  ]
}
```

Keep the filter narrow. Timing code runs on every call, so instrumenting a method called millions of
times a second costs more than sampling does.

### Cooperative Sampling (JEP 518, final)

There's nothing to type for this one; it changes how JFR's sampler works inside the JVM. Until Java
24, JFR suspended a thread wherever it happened to be and walked its stack from outside, which meant
guessing at half-built stack frames, and that was a source of rare crashes. Now the sampler only
notes where the thread was, and the thread walks its own stack at its next safepoint (a point where
the JVM knows the exact state of every frame). The sample still records where the thread was when it
was stopped, so the profile shows where the time really goes instead of piling up at safepoints.

---

## Arrived in an Update: Post-Quantum TLS in 25.0.5

Updates to an LTS release are mostly bug and security fixes, but 25.0.5, released on 20 October
2026, also includes a backport of [JEP 527](https://openjdk.org/jeps/527), TLS 1.3 hybrid key
exchange, from Java 27. A hybrid key exchange combines X25519 (the classic elliptic-curve exchange)
with ML-KEM (the post-quantum key exchange that NIST, the US standards body, standardized; Java has
had it since Java 24), and the connection stays private as long as either one holds. It matters for
traffic someone records today to decrypt once quantum computers can break X25519. From 25.0.5,
`X25519MLKEM768` is the first group a Java client offers, ahead of plain `X25519`.

`TlsKeyExchange.java` asks Cloudflare's trace page which key exchange the connection used:

```java
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

// Cloudflare's trace page reports, among other things, the TLS key exchange the client used.
void main() throws Exception {
    var request = HttpRequest.newBuilder(URI.create("https://www.cloudflare.com/cdn-cgi/trace")).build();
    String body = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).body();
    body.lines()
            .filter(line -> line.startsWith("tls=") || line.startsWith("kex="))
            .forEach(IO::println);
}
```

Compile it once, then run the class on the local 25.0.3 and on a 25.0.5.1 image (25.0.5.1 is a patch
release of 25.0.5 from 17 November 2026, so it has the backport too):

```bash
javac -d kex TlsKeyExchange.java
java -cp kex TlsKeyExchange
docker run --rm -v "$PWD/kex:/k:ro" eclipse-temurin:25.0.5.1_2-jre-alpine java -cp /k TlsKeyExchange
```

```text
tls=TLSv1.3
kex=X25519
tls=TLSv1.3
kex=X25519MLKEM768
```

Same code, same server; only the JDK update changed. The trace page also returns your public IP
address, which is why the program prints only two of its lines. On a corporate network that inspects
TLS, the connection Cloudflare sees is the one from the company proxy, so `kex` reports the proxy's
key exchange, not your JVM's.

---

## Coming From Java 21: What 22, 23 and 24 Already Finalized

Java 22, 23 and 24 weren't LTS releases, so most teams skip them and go straight from 21 to 25. For
those teams, everything those three releases finalized is new as well, and an interviewer asking
about Java 25 may mean all of it. These five come up the most. Their files are in the companion's
`from-21` folder.

### Unnamed Variables and Patterns (JEP 456, Java 22)

`_` stands for a variable or a pattern component you don't need. It tells the reader, and the
compiler, that ignoring it is deliberate. `Unnamed.java`:

```java
record Order(String id, String customer, double total) {}

void main() {
    List<Order> orders = List.of(
            new Order("ORD-1", "ada", 32.00),
            new Order("ORD-2", "linus", 12.50));

    // A pattern that only needs some of the record's components
    for (Order order : orders) {
        String text = switch (order) {
            case Order(String id, _, double total) when total > 20 -> id + " is a big order";
            case Order(String id, _, _) -> id + " is a small order";
        };
        IO.println(text);
    }

    // A lambda parameter and a caught exception you don't use
    Map<String, Integer> stock = Map.of("book", 3);
    stock.forEach((_, count) -> IO.println("in stock: " + count));
    try {
        Integer.parseInt("not a number");
    } catch (NumberFormatException _) {
        IO.println("not a number, using 0");
    }
}
```

```bash
java Unnamed.java
```

```text
ORD-1 is a big order
ORD-2 is a small order
in stock: 3
not a number, using 0
```

**In Kotlin:** the same `_`, which Kotlin has long allowed for unused lambda parameters and in
destructuring declarations such as `val (_, count) = pair`.

### Stream Gatherers (JEP 485, Java 24)

`Stream.gather` adds your own intermediate operations (the steps between a stream's source and its
terminal operation, such as `map` and `filter`). Until Java 24 the set was fixed, and anything else,
such as windows or a running total, meant collecting to a list and starting over. The `Gatherers`
class has ready-made ones, and `Gatherer.ofSequential` builds your own from a piece of state and a
function. `StreamGatherers.java`:

```java
import java.util.stream.Gatherer;
import java.util.stream.Gatherers;

void main() {
    List<Integer> prices = List.of(10, 12, 11, 15, 14, 18, 20);

    // Built-in gatherers: fixed and sliding windows, a running total
    IO.println(prices.stream().gather(Gatherers.windowFixed(3)).toList());
    IO.println(prices.stream().gather(Gatherers.windowSliding(3)).toList());
    IO.println(prices.stream().gather(Gatherers.scan(() -> 0, Integer::sum)).toList());

    // A gatherer of your own: keep only the values higher than every value before them
    IO.println(prices.stream().gather(newHighs()).toList());

    // Up to 4 slow calls at a time, on virtual threads, results still in order
    long start = System.nanoTime();
    List<String> quotes = Stream.of("sku-1", "sku-2", "sku-3", "sku-4", "sku-5", "sku-6", "sku-7", "sku-8")
            .gather(Gatherers.mapConcurrent(4, sku -> slowQuote(sku)))
            .toList();
    long tenths = (System.nanoTime() - start) / 100_000_000;
    IO.println(quotes + " in about " + tenths * 100 + " ms");
}

String slowQuote(String sku) {
    try {
        Thread.sleep(100); // a remote call
    } catch (InterruptedException e) {
        throw new IllegalStateException(e);
    }
    return sku + "=9.99";
}

Gatherer<Integer, ?, Integer> newHighs() {
    return Gatherer.ofSequential(
            () -> new int[] {Integer.MIN_VALUE},          // state: the highest value so far
            (highest, price, downstream) -> {
                if (price > highest[0]) {
                    highest[0] = price;
                    return downstream.push(price);        // emit it
                }
                return true;                              // skip it, keep going
            });
}
```

```bash
java StreamGatherers.java
```

```text
[[10, 12, 11], [15, 14, 18], [20]]
[[10, 12, 11], [12, 11, 15], [11, 15, 14], [15, 14, 18], [14, 18, 20]]
[10, 22, 33, 48, 62, 80, 100]
[10, 12, 15, 18, 20]
[sku-1=9.99, sku-2=9.99, sku-3=9.99, sku-4=9.99, sku-5=9.99, sku-6=9.99, sku-7=9.99, sku-8=9.99] in about 200 ms
```

The custom gatherer returns `true` to ask for more elements; returning `false` would end the stream
early. `mapConcurrent(4, ...)` runs the function on virtual threads, at most 4 at a time, and keeps
the results in their original order: 8 calls of 100 ms took about 200 ms instead of 800.

**In Kotlin:** the collection functions already cover most of this: `chunked(3)`, `windowed(3)` and
`runningReduce(Int::plus)` are the first three lines. For the concurrent map you'd use coroutines.

### Foreign Function & Memory API (JEP 454, Java 22)

FFM calls native code, such as a C library, and works with memory outside the Java heap, all from
plain Java. It replaces JNI (the Java Native Interface), which needed C glue code compiled for every
platform. `Linker` finds and calls the native function, `Arena` decides when native memory is freed,
and `MemorySegment` is a bounds-checked view of that memory. The `java.lang.foreign` and
`java.lang.invoke` packages are in `java.base`, so this compact source file needs no imports for
them. `NativeCall.java`:

```java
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
```

```bash
java NativeCall.java
```

```text
WARNING: A restricted method in java.lang.foreign.Linker has been called
WARNING: java.lang.foreign.Linker::downcallHandle has been called by NativeCall in an unnamed module (file:/path/to/from-21/NativeCall.java)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled

strlen says 12
```

Native code can crash the JVM, so `Linker::downcallHandle` is a restricted method, and the JVM warns
the first time code uses one. Allow it explicitly and the warning goes away:

```bash
java --enable-native-access=ALL-UNNAMED NativeCall.java
```

```text
strlen says 12
```

`ALL-UNNAMED` covers code on the class path; a modular application names its modules instead. For a
real C library you don't write the descriptors by hand: the `jextract` tool generates them from the
library's header file.

**In Kotlin:** it's a Java API, so Kotlin on the JVM calls it the same way.

### Virtual Threads Without Pinning (JEP 491, Java 24)

Virtual threads run on a few OS threads called carriers. When a virtual thread blocks, it normally
steps off its carrier so another one can run. In Java 21 that didn't happen inside a `synchronized`
block: the virtual thread stayed pinned to its carrier while it blocked, and enough of them could
stall a whole application. Since Java 24 a virtual thread unmounts inside `synchronized` too, so the
old advice to replace `synchronized` with `ReentrantLock` is mostly out of date.

`Pinning.java` runs 100 virtual threads that each block for 100 ms inside `synchronized`, on 4
carriers:

```java
import java.util.concurrent.Executors;

// 100 virtual threads, each sleeping 100 ms while it holds its own lock.
public class Pinning {
    public static void main(String[] args) {
        long start = System.nanoTime();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 100; i++) {
                Object lock = new Object();
                executor.submit(() -> {
                    synchronized (lock) {
                        sleep(100); // a blocking call inside synchronized
                    }
                });
            }
        }
        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("Java " + Runtime.version().feature() + ": took " + (millis / 100) * 100 + " ms");
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
```

Compile it once for Java 21, then run the same class on the local JDK 25 and in a Java 21 image.
`jdk.virtualThreadScheduler.parallelism` sets the number of carriers:

```bash
javac --release 21 -d classes Pinning.java
java -Djdk.virtualThreadScheduler.parallelism=4 -cp classes Pinning
docker run --rm -v "$PWD/classes:/p:ro" eclipse-temurin:21-jre java -Djdk.virtualThreadScheduler.parallelism=4 -cp /p Pinning
```

```text
Java 25: took 100 ms
Java 21: took 2500 ms
```

On Java 21 the 4 carriers take the tasks four at a time: 100 / 4 × 100 ms = 2.5 seconds. On Java 25
all 100 sleep at once.

**In Kotlin:** `synchronized(lock) { }` and `@Synchronized` compile to the same JVM monitors (the
lock every object carries, which `synchronized` uses), so this fixes Kotlin code running on virtual
threads too.

### Markdown Documentation Comments (JEP 467, Java 23)

Javadoc comments that start with `///` are written in Markdown instead of HTML. `Totals.java`:

```java
import java.util.List;

/// Money helpers for the checkout.
///
/// Doc comments that start with `///` are written in **Markdown** instead of HTML:
///
/// - `code` spans instead of `{@code ...}`
/// - lists without `<ul>` and `<li>`
/// - links to other code as [List#of()] instead of `{@link List#of()}`
public class Totals {

    private Totals() {}

    /// Adds up the prices, in cents.
    ///
    /// @param prices the prices in cents; an empty list gives `0`
    /// @return the sum of all prices
    public static long sum(List<Long> prices) {
        return prices.stream().mapToLong(Long::longValue).sum();
    }
}
```

```bash
javadoc -quiet -d docs Totals.java
grep -A6 '<div class="block"><p>Money' docs/Totals.html
```

```text
<div class="block"><p>Money helpers for the checkout.</p>
<p>Doc comments that start with <code>///</code> are written in <strong>Markdown</strong> instead of HTML:</p>
<ul>
<li><code>code</code> spans instead of <code>{@code ...}</code></li>
<li>lists without <code>&lt;ul&gt;</code> and <code>&lt;li&gt;</code></li>
<li>links to other code as <a href="https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/List.html#of()" title="class or interface in java.util" class="external-link"><code>List.of()</code></a> instead of <code>{@link List#of()}</code></li>
</ul>
```

`**Markdown**` became `<strong>`, the list became `<ul>`, and `[List#of()]` became a link to the
JDK's own documentation.

**In Kotlin:** KDoc has always used Markdown, so this is Java catching up.

### The Rest, in One Line Each

- **Multi-file source programs (JEP 458, Java 22):** `java Main.java` also compiles the other source
  files that `Main` uses, so a small program can grow past one file without a build tool.
- **Region pinning for G1 (JEP 423, Java 22):** G1 (the default garbage collector) no longer has to
  stop collecting while native code holds a Java array or string through JNI's critical functions.
- **Generational ZGC by default (JEP 474, Java 23):** ZGC uses its generational mode unless told
  otherwise, and Java 24 removed the other mode.
- **Late barrier expansion for G1 (JEP 475, Java 24):** G1's barriers (the extra code the JIT adds
  around reference writes so the collector can track them) are now added late in JIT compilation,
  which saves compilation time. Nothing changes in your code.
- **Class-File API (JEP 484, Java 24):** a standard API to read and write `.class` files, for the
  tools that used to need a library like ASM.
- **ML-KEM and ML-DSA (JEPs 496 and 497, Java 24):** post-quantum key exchange and signatures, the
  NIST standards.
- **Security Manager permanently disabled (JEP 486, Java 24):** the old sandbox for untrusted code
  is gone for good, and `System.setSecurityManager` throws
  `UnsupportedOperationException: Setting a Security Manager is not supported`.
- **Run-time images without JMODs (JEP 493, Java 24):** `jlink` (the tool that builds a trimmed-down
  runtime with only the modules an application needs) no longer needs the JDK's `jmods` folder of
  packaged modules, so a JDK can ship without it and be smaller. Temurin 25 is built this way.
- **Warnings for `sun.misc.Unsafe` memory access (JEPs 471 and 498, Java 23 and 24):**
  `sun.misc.Unsafe` is an internal class some libraries use for raw memory access. Java 23
  deprecated its memory methods for removal, and since Java 24 the first call to one of them prints
  `WARNING: A terminally deprecated method in sun.misc.Unsafe has been called`. If you see it,
  update the library that made the call.
- **Warnings for JNI (JEP 472, Java 24):** loading native code through JNI (`System.loadLibrary` or
  `System.load`) prints the same restricted-method warning as the FFM example above, naming
  `java.lang.System` instead of `Linker`. Any library with a native part on the class path triggers
  it, and `--enable-native-access=ALL-UNNAMED` silences it.

---

## What Happened to the Previews Next

Java 26 and Java 27 have shipped since, and the preview features kept moving. According to Oracle's
[Java 26](https://docs.oracle.com/en/java/javase/26/) and
[Java 27](https://docs.oracle.com/en/java/javase/27/) documentation:

- **Primitive patterns** had a fourth preview in 26 (JEP 530) and a fifth in 27 (JEP 532).
- **Stable values** became **lazy constants** in 26: `LazyConstant.of(supplier)`, plus `List.ofLazy`
  and `Map.ofLazy`. They're still a preview in 27 (JEP 531), so `StableValue` exists only in
  Java 25.
- **Structured concurrency** was previewed again in 26 (JEP 525) and 27 (JEP 533), and its API
  changed both times. In 26, `allSuccessfulOrThrow()` gives a `List` of results instead of a
  `Stream` of subtasks, and `anySuccessfulResultOrThrow()` became `anySuccessfulOrThrow()`. In 27,
  `join()` reports failures as `ExecutionException`, and `awaitAll()` and the scope's own
  `FailedException` and `TimeoutException` classes are gone.
- **PEM encodings** are still a preview in 27, where the encoder takes a `BinaryEncodable` instead
  of a `DEREncodable`.

That's the preview rule from the start of the article in practice. Run with `java --enable-preview`
in the `eclipse-temurin:26-jdk-alpine` and `27-jdk-alpine` images, `PrimitivePatterns.java` and
`Pem.java` still work, while `StableValues.java` and `StructuredConcurrency.java` no longer compile.

---

## The Interview Cheat Sheet

| JEP | Feature                                         | Status in 25    | In one line                                                          |
| --- | ----------------------------------------------- | --------------- | -------------------------------------------------------------------- |
| 512 | Compact source files and instance main          | Final           | `void main()` in a file with no class; `IO.println`                  |
| 511 | Module import declarations                      | Final           | `import module java.base;` imports a module's packages               |
| 513 | Flexible constructor bodies                     | Final           | Validate and assign fields before `super(...)`                       |
| 507 | Primitive types in patterns, instanceof, switch | Third preview   | `x instanceof byte b` matches only if it fits                        |
| 506 | Scoped values                                   | Final           | Read-only, block-scoped `ThreadLocal` replacement                    |
| 505 | Structured concurrency                          | Fifth preview   | `StructuredTaskScope.open()` plus joiners; Kotlin's `coroutineScope` |
| 502 | Stable values                                   | Preview         | Set-once value the JIT can constant-fold; `by lazy`                  |
| 510 | Key derivation function API                     | Final           | `KDF.getInstance("HKDF-SHA256")`                                     |
| 470 | PEM encodings of cryptographic objects          | Preview         | `PEMEncoder` / `PEMDecoder`                                          |
| 508 | Vector API                                      | Tenth incubator | SIMD from Java; waits for Valhalla                                   |
| 519 | Compact object headers                          | Final, opt-in   | 8-byte headers: `-XX:+UseCompactObjectHeaders`                       |
| 521 | Generational Shenandoah                         | Final, opt-in   | `-XX:ShenandoahGCMode=generational`                                  |
| 514 | AOT command-line ergonomics                     | Final           | One training run: `-XX:AOTCacheOutput=app.aot`                       |
| 515 | AOT method profiling                            | Final           | The AOT cache also stores JIT profiles                               |
| 503 | Remove the 32-bit x86 port                      | Removal         | No more 32-bit x86 builds                                            |
| 509 | JFR CPU-time profiling                          | Experimental    | `jdk.CPUTimeSample`, Linux only                                      |
| 520 | JFR method timing and tracing                   | Final           | `method-timing=Class::method` with no agent                          |
| 518 | JFR cooperative sampling                        | Final           | Stack walks at safepoints: fewer crashes                             |

And the five from Java 22 to 24 that come up most:

| JEP | Feature                         | Final in | In one line                                   |
| --- | ------------------------------- | -------- | --------------------------------------------- |
| 456 | Unnamed variables and patterns  | 22       | `_` for what you don't use                    |
| 454 | Foreign Function & Memory API   | 22       | Call C libraries without JNI                  |
| 467 | Markdown documentation comments | 23       | `///` Javadoc written in Markdown             |
| 485 | Stream gatherers                | 24       | Your own intermediate operations: `gather()`  |
| 491 | Virtual threads without pinning | 24       | Blocking inside `synchronized` no longer pins |

If an interviewer asks for the highlights, three answers cover most of it. For the language: Java
got simpler to start with (compact source files, module imports) and safer constructors. For
concurrency: scoped values are final, while structured concurrency is still a preview whose API
keeps changing, and since Java 24 virtual threads no longer get stuck inside `synchronized`. For
operations: the AOT cache and compact headers make the same application start faster and use less
memory, with no code changes.

---

_Every example lives in
[the companion folder](https://github.com/dionisioC/blog/tree/main/posts/2026-12-java-25-features/code):
one file per feature, the AOT, JFR and Java 22–24 examples in their own subfolders, and a
`run-all.sh` that checks for JDK 25 and runs every Java example except the one that needs the
network._
