package pzfb;

import java.io.File;
import java.io.InputStream;
import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * PZFB loader — Project Zomboid's launcher starts this class instead of the game (since PZFB 1.9.0).
 *
 * PZ 42.22 signs projectzomboid.jar. The JVM rejects an unsigned class in a package that also
 * holds signed classes ("signer information does not match"), so PZFB's old way — loose
 * zombie/core/Color*.class files in the game folder — stops the game before its main().
 *
 * Instead, pzfb.Setup points the launcher (ProjectZomboid64.json "mainClass", and the java line
 * of the Windows .bat launchers) at this class. Before any game class runs, main() defines
 * PZFB's zombie.core.Color classes through a full-privilege Lookup on a zombie.core class of the
 * game jar, so they get that class's protection domain, then calls the game's real main
 * (zombie.gameStates.MainScreenState) with the same arguments on the same thread.
 *
 * Where the class files come from, first usable wins:
 *   1. the PZFB mod folder named in &lt;Zomboid&gt;/Lua/pzfb_boot.txt, which PZFB's Lua rewrites at
 *      every game start (so a Workshop update of PZFB takes effect without reinstalling);
 *   2. the copy embedded in this jar (pzfb/classes/), from the version that was installed.
 *
 * Contract: main() never fails because of PZFB. Every problem is caught, reported in
 * &lt;Zomboid&gt;/Lua/pzfb_boot_status.txt and the "pzfb.boot" system property, and the game starts
 * with its own Color class. Only an exception thrown by the game's own main() propagates.
 *
 * With -Dpzfb.boot.dryrun=1 (used by pzfb.Setup's self-test) nothing is published and the game
 * is not started: the classes are defined, Color is initialised and checked, and one result
 * line starting with "PZFB-BOOT-DRYRUN" is printed.
 */
public final class Boot {

    static final String GAME_MAIN = "zombie.gameStates.MainScreenState";
    /** A zombie.core class from the game jar; PZFB's classes are defined next to it. */
    static final String ANCHOR = "zombie.core.Core";
    static final String COLOR = "zombie.core.Color";
    static final String PATHS_FILE = "pzfb_boot.txt";
    static final String STATUS_FILE = "pzfb_boot_status.txt";
    static final String PROPERTIES_FILE = "boot.properties";
    static final String EMBEDDED_DIR = "pzfb/classes/";

    private Boot() {}

    /** What happened while loading; one instance per launch. */
    static final class Report {
        String version = "?";
        String result = "failed";      // ok | failed
        String source = "none";        // moddir | embedded | none
        String sourcePath = "";
        int classes = 0;
        final List<String> defined = new ArrayList<>();  // binary names, in definition order
        final List<String> notes = new ArrayList<>();

        void note(String s) { notes.add(s); }

        String summary() {
            StringBuilder b = new StringBuilder(version).append(' ').append(result).append(' ').append(source);
            if (classes > 0) b.append(' ').append(classes).append(" classes");
            return b.toString();
        }
    }

    public static void main(String[] args) throws Throwable {
        if (args == null) args = new String[0];
        boolean dryrun = "1".equals(System.getProperty("pzfb.boot.dryrun"));
        Report r = new Report();
        try {
            load(args, r);
        } catch (Throwable t) {
            r.result = "failed";
            r.note("unexpected error: " + t);
        }
        if (dryrun) {
            dryrunCheck(r);
            return;
        }
        try {
            publish(args, r);
        } catch (Throwable ignore) {
            // reporting is best-effort; never block the game
        }
        startGame(args);
    }

    // ------------------------------------------------------------------ loading

    static final class ClassSet {
        final String source;
        final String path;
        final List<String> names = new ArrayList<>();   // binary names, e.g. zombie.core.Color$1
        final List<byte[]> bytes = new ArrayList<>();

        ClassSet(String source, String path) {
            this.source = source;
            this.path = path;
        }
    }

    static void load(String[] args, Report r) {
        r.version = version();
        int maxMajor = 44 + Runtime.version().feature();

        List<ClassSet> candidates = new ArrayList<>();
        Path zomboid = zomboidDir(args);
        String classDir = readPaths(zomboid, r).get("classDir");
        if (classDir != null && !classDir.isEmpty()) {
            try {
                ClassSet fromMod = readDir(Paths.get(classDir));
                if (fromMod != null) candidates.add(fromMod);
                else r.note("no Color.dat in " + classDir);
            } catch (Throwable t) {
                r.note("mod folder unreadable (" + classDir + "): " + t);
            }
        }
        try {
            ClassSet embedded = readEmbedded();
            if (embedded != null) candidates.add(embedded);
            else r.note("no embedded class files in the loader jar");
        } catch (Throwable t) {
            r.note("embedded class files unreadable: " + t);
        }

        for (ClassSet set : candidates) {
            String problem = validate(set, maxMajor);
            if (problem != null) {
                r.note(set.source + " class files skipped: " + problem);
                continue;
            }
            define(set, r);
            return; // defined (r.result = ok) or failed part-way: never retry with a second set
        }
        if (candidates.isEmpty()) r.note("no class files found");
        r.result = "failed";
    }

    /** Define every class of a validated set: inner classes first, Color last (see below). */
    static void define(ClassSet set, Report r) {
        r.source = set.source;
        r.sourcePath = set.path;
        int colorIndex = set.names.indexOf(COLOR);
        try {
            Class<?> anchor = Class.forName(ANCHOR, false, Boot.class.getClassLoader());
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(anchor, MethodHandles.lookup());
            // Inner classes before Color: if the JVM verifies Color eagerly and needs one of them
            // (e.g. a Thread subclass), it must find PZFB's copy instead of looking on the class path.
            for (int k = 0; k < set.names.size(); k++) {
                if (k == colorIndex) continue;
                lookup.defineClass(set.bytes.get(k));
                r.defined.add(set.names.get(k));
                r.classes++;
            }
            lookup.defineClass(set.bytes.get(colorIndex));
            r.defined.add(COLOR);
            r.classes++;
            r.result = "ok";
        } catch (LinkageError e) {
            r.result = "failed";
            String msg = String.valueOf(e.getMessage());
            if (r.classes == 0 && msg.contains("duplicate")) {
                r.note("zombie.core.Color was already loaded before PZFB's loader ran"
                        + " (another Java mod or agent loads it first): " + e);
            } else {
                r.note("defining the class files failed after " + r.classes + " of " + set.names.size() + ": " + e);
            }
        } catch (Throwable t) {
            r.result = "failed";
            r.note("defining the class files failed after " + r.classes + " of " + set.names.size() + ": " + t);
        }
    }

    /** The Color*.dat files of a PZFB mod folder (…/media/pzfb), or null when it has no Color.dat. */
    static ClassSet readDir(Path dir) throws IOException {
        if (!Files.isRegularFile(dir.resolve("Color.dat"))) return null;
        ClassSet set = new ClassSet("moddir", dir.toString());
        List<Path> files = new ArrayList<>();
        try (Stream<Path> s = Files.list(dir)) {
            s.forEach(files::add);
        }
        Collections.sort(files);
        for (Path f : files) {
            String fn = f.getFileName().toString();
            if (!isColorDat(fn) || !Files.isRegularFile(f)) continue;
            set.names.add("zombie.core." + fn.substring(0, fn.length() - 4));
            set.bytes.add(Files.readAllBytes(f));
        }
        return set;
    }

    static boolean isColorDat(String fn) {
        return fn.equals("Color.dat") || (fn.startsWith("Color$") && fn.endsWith(".dat") && fn.length() > 10);
    }

    /** The copy embedded at build time (pzfb/classes/index.txt lists the file names). */
    static ClassSet readEmbedded() throws IOException {
        byte[] index = resource(EMBEDDED_DIR + "index.txt");
        if (index == null) return null;
        URL where = Boot.class.getProtectionDomain().getCodeSource().getLocation();
        ClassSet set = new ClassSet("embedded", String.valueOf(where));
        for (String line : new String(index, StandardCharsets.UTF_8).split("\\r?\\n")) {
            String fn = line.trim();
            if (fn.isEmpty() || fn.startsWith("#")) continue;
            if (!isColorDat(fn)) throw new IOException("bad index entry " + fn);
            byte[] b = resource(EMBEDDED_DIR + fn);
            if (b == null) throw new IOException("missing " + EMBEDDED_DIR + fn);
            set.names.add("zombie.core." + fn.substring(0, fn.length() - 4));
            set.bytes.add(b);
        }
        return set.names.isEmpty() ? null : set;
    }

    private static byte[] resource(String name) throws IOException {
        try (InputStream in = Boot.class.getClassLoader().getResourceAsStream(name)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    /** null when every class file is well-formed, matches its file name and runs on this JVM. */
    static String validate(ClassSet set, int maxMajor) {
        if (!set.names.contains(COLOR)) return "Color.dat is missing";
        for (int k = 0; k < set.names.size(); k++) {
            String name = set.names.get(k);
            byte[] b = set.bytes.get(k);
            if (b.length < 32) return name + " is truncated (" + b.length + " bytes)";
            if ((b[0] & 0xFF) != 0xCA || (b[1] & 0xFF) != 0xFE || (b[2] & 0xFF) != 0xBA || (b[3] & 0xFF) != 0xBE) {
                return name + " is not a class file";
            }
            int major = ((b[6] & 0xFF) << 8) | (b[7] & 0xFF);
            if (major > maxMajor) {
                return name + " needs Java " + (major - 44) + " but this game runs Java " + (maxMajor - 44);
            }
            String internal;
            try {
                internal = thisClassName(b);
            } catch (RuntimeException e) {
                return name + " is damaged (" + e + ")";
            }
            if (!internal.equals(name.replace('.', '/'))) {
                return "file for " + name + " contains " + internal;
            }
        }
        return null;
    }

    /** Internal name of the class a class file defines (walks the constant pool). */
    static String thisClassName(byte[] b) {
        int count = u2(b, 8);
        int[] offsets = new int[count];
        int p = 10;
        for (int idx = 1; idx < count; idx++) {
            offsets[idx] = p;
            int tag = b[p] & 0xFF;
            switch (tag) {
                case 1: p += 3 + u2(b, p + 1); break;                   // Utf8
                case 3: case 4: p += 5; break;                          // Integer, Float
                case 5: case 6: p += 9; idx++; break;                   // Long, Double (two slots)
                case 7: case 8: case 16: case 19: case 20: p += 3; break; // Class, String, MethodType, Module, Package
                case 9: case 10: case 11: case 12: case 17: case 18: p += 5; break;
                case 15: p += 4; break;                                 // MethodHandle
                default: throw new IllegalStateException("constant pool tag " + tag);
            }
            if (p > b.length) throw new IllegalStateException("constant pool overruns the file");
        }
        int thisClass = u2(b, p + 2);
        if (thisClass <= 0 || thisClass >= count) throw new IllegalStateException("bad this_class");
        int cls = offsets[thisClass];
        if ((b[cls] & 0xFF) != 7) throw new IllegalStateException("this_class is not a Class entry");
        int nameIdx = u2(b, cls + 1);
        if (nameIdx <= 0 || nameIdx >= count) throw new IllegalStateException("bad class name index");
        int utf = offsets[nameIdx];
        if ((b[utf] & 0xFF) != 1) throw new IllegalStateException("class name is not Utf8");
        int len = u2(b, utf + 1);
        if (utf + 3 + len > b.length) throw new IllegalStateException("class name overruns the file");
        return new String(b, utf + 3, len, StandardCharsets.ISO_8859_1); // class names here are ASCII
    }

    private static int u2(byte[] b, int p) {
        if (p + 1 >= b.length) throw new IllegalStateException("unexpected end of the class file");
        return ((b[p] & 0xFF) << 8) | (b[p + 1] & 0xFF);
    }

    // ------------------------------------------------------------------ files

    /** Implementation-Version of this jar (set by build.sh), "?" when run outside a jar. */
    static String version() {
        Package p = Boot.class.getPackage();
        String v = p == null ? null : p.getImplementationVersion();
        return v == null || v.isEmpty() ? "?" : v;
    }

    /** PZ's user folder, computed the way PZ does (ZomboidFileSystem.getCacheDir / -cachedir=). */
    static Path zomboidDir(String[] args) {
        for (String a : args) {
            if (a != null && a.startsWith("-cachedir=")) {
                String d = a.substring("-cachedir=".length()).trim();
                if (!d.isEmpty()) return Paths.get(d).toAbsolutePath();
            }
        }
        String root = System.getProperty("deployment.user.cachedir");
        if (root == null) root = System.getProperty("user.home");
        return Paths.get(root + File.separator + "Zomboid");
    }

    /** key=value lines of &lt;Zomboid&gt;/Lua/pzfb_boot.txt (empty map when absent). */
    static Map<String, String> readPaths(Path zomboid, Report r) {
        Map<String, String> m = new LinkedHashMap<>();
        Path f = zomboid.resolve("Lua").resolve(PATHS_FILE);
        try {
            if (!Files.isRegularFile(f)) return m;
            for (String line : new String(Files.readAllBytes(f), StandardCharsets.UTF_8).split("\\r?\\n")) {
                int eq = line.indexOf('=');
                if (line.startsWith("#") || eq <= 0) continue;
                m.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        } catch (Throwable t) {
            if (r != null) r.note("could not read " + f + ": " + t);
        }
        return m;
    }

    /** System property (read by Color.fbBootInfo) + status file (read by PZFB's Lua). */
    static void publish(String[] args, Report r) {
        String summary = r.summary();
        System.setProperty("pzfb.boot", summary);
        System.out.println("[PZFB] loader " + summary + (r.notes.isEmpty() ? "" : " - " + String.join("; ", r.notes)));
        StringBuilder b = new StringBuilder();
        b.append("# Written by PZFB's loader (pzfb.Boot) every time Project Zomboid starts.\n");
        b.append("time=").append(System.currentTimeMillis()).append('\n');
        b.append("version=").append(r.version).append('\n');
        b.append("result=").append(r.result).append('\n');
        b.append("source=").append(r.source).append('\n');
        b.append("sourcePath=").append(oneLine(r.sourcePath)).append('\n');
        b.append("classes=").append(r.classes).append('\n');
        b.append("java=").append(Runtime.version()).append('\n');
        for (String n : r.notes) b.append("note=").append(oneLine(n)).append('\n');
        try {
            Path lua = zomboidDir(args).resolve("Lua");
            Files.createDirectories(lua);
            Path tmp = lua.resolve(STATUS_FILE + ".tmp");
            Files.write(tmp, b.toString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(tmp, lua.resolve(STATUS_FILE), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Files.write(lua.resolve(STATUS_FILE), b.toString().getBytes(StandardCharsets.UTF_8));
                Files.deleteIfExists(tmp);
            }
        } catch (Throwable ignore) {
            // the property above is enough for Lua when this folder is not writable
        }
    }

    private static String oneLine(String s) {
        return s == null ? "" : s.replace('\r', ' ').replace('\n', ' ');
    }

    // ------------------------------------------------------------------ the game

    /** The main class to hand over to: boot.properties next.main (written by Setup), else MainScreenState. */
    static String nextMain() {
        try {
            URL where = Boot.class.getProtectionDomain().getCodeSource().getLocation();
            Path jar = Paths.get(where.toURI());
            Path props = jar.getParent() == null ? null : jar.getParent().resolve(PROPERTIES_FILE);
            if (props != null && Files.isRegularFile(props)) {
                Properties p = new Properties();
                try (InputStream in = Files.newInputStream(props)) {
                    p.load(in);
                }
                String next = p.getProperty("next.main", "").trim();
                if (isClassName(next) && !next.startsWith("pzfb.")) return next;
            }
        } catch (Throwable ignore) {
            // fall through to the default
        }
        return GAME_MAIN;
    }

    static boolean isClassName(String s) {
        return s != null && s.matches("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*");
    }

    static void startGame(String[] args) throws Throwable {
        ClassLoader cl = Boot.class.getClassLoader();
        String next = nextMain();
        Class<?> main;
        try {
            main = Class.forName(next, true, cl);
        } catch (ClassNotFoundException e) {
            if (next.equals(GAME_MAIN)) throw e;
            main = Class.forName(GAME_MAIN, true, cl);
        }
        MethodHandle mh = MethodHandles.publicLookup()
                .findStatic(main, "main", MethodType.methodType(void.class, String[].class));
        mh.invokeExact(args);
    }

    // ------------------------------------------------------------------ self-test

    /** Setup's self-test: initialise Color, check it is PZFB's, print one result line. */
    static void dryrunCheck(Report r) {
        String line;
        try {
            if (!"ok".equals(r.result)) {
                line = "PZFB-BOOT-DRYRUN FAIL " + String.join("; ", r.notes);
            } else {
                Class<?> color = Class.forName(COLOR, true, Boot.class.getClassLoader());
                Object api = color.getMethod("fbApiLevel").invoke(null);
                Object ver = color.getMethod("fbVersion").invoke(null);
                Class<?> anchor = Class.forName(ANCHOR, false, Boot.class.getClassLoader());
                // Every class PZFB defined must resolve to PZFB's copy (same domain as the game jar),
                // never to a loose file on the class path.
                boolean sameDomain = true;
                List<String> badNest = new ArrayList<>();
                for (String n : r.defined) {
                    Class<?> c = Class.forName(n, false, Boot.class.getClassLoader());
                    if (c.getProtectionDomain() != anchor.getProtectionDomain()) sameDomain = false;
                    // Inner classes reach Color's private members as nestmates; getNestHost() runs the
                    // same validation the JVM does on such an access (it returns the class itself on failure).
                    if (c != color && c.getNestHost() != color) badNest.add(n);
                }
                if (!badNest.isEmpty()) {
                    throw new IllegalStateException("nest host check failed for " + badNest);
                }
                line = "PZFB-BOOT-DRYRUN OK version=" + ver + " api=" + api + " source=" + r.source
                        + " classes=" + r.classes + " domain=" + (sameDomain ? "game-jar" : "OTHER")
                        + (r.notes.isEmpty() ? "" : " notes=" + String.join("; ", r.notes));
                if (!sameDomain) line = line.replace("DRYRUN OK", "DRYRUN FAIL");
            }
        } catch (Throwable t) {
            line = "PZFB-BOOT-DRYRUN FAIL " + t + (r.notes.isEmpty() ? "" : " notes=" + String.join("; ", r.notes));
        }
        System.out.println(line);
        System.out.flush();
    }
}
