package pzfb;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * PZFB installer / uninstaller (since 1.9.0). Run with Project Zomboid's own Java from the
 * PZ install folder (the folder that holds projectzomboid.jar):
 *
 *   Windows:  jre64\bin\java.exe -cp pzfb\pzfb-setup.jar pzfb.Setup install
 *   Linux:    jre64/bin/java -cp pzfb/pzfb-setup.jar pzfb.Setup install
 *
 * Commands: install | uninstall | status.  Options: --game DIR (default: current folder),
 * --no-selftest (tests only).
 *
 * install:
 *   1. checks the folder and that PZ's Java can run PZFB's class files (Java 25+);
 *   2. copies this jar to pzfb/pzfb-boot-VERSION.jar (a new name per version, so a running
 *      game that holds the old jar open never blocks an update);
 *   3. plans the launcher changes in memory: ProjectZomboid64.json (and .site.json if present)
 *      get "mainClass": "pzfb/Boot" plus the jar on "classpath"; every other key and value is
 *      kept. The Windows .bat launchers get the same two changes, but only when their layout is
 *      recognised (SET PZ_CLASSPATH=... and "-cp %PZ_CLASSPATH% zombie.gameStates.MainScreenState");
 *      anything else is left alone;
 *   4. self-test: starts PZ's Java once with the resulting class path and pzfb.Boot in dry-run
 *      mode against the real game jar. If PZFB's Color does not come out right, nothing is changed;
 *   5. writes the files (each one backed up once as NAME.pzfb-backup; on any write error the files
 *      already written are restored), then deletes old loose zombie/core/Color*.class files, which
 *      stop a signed game (PZ 42.22+) from starting, and older loader jars.
 *
 * uninstall: reverts exactly those launcher changes, then deletes the loose class files and the
 * loader files. Steam's "Verify integrity of game files" also restores the launcher files.
 *
 * Exit code 0 = success; anything else = nothing (or nothing harmful) was changed, see the output.
 */
public final class Setup {

    static final String OUR_MAIN = "pzfb/Boot";
    static final String OUR_MAIN_DOTS = "pzfb.Boot";
    static final String GAME_MAIN = "zombie/gameStates/MainScreenState";
    static final String SERVER_MAIN = "zombie/network/GameServer";
    static final String[] JSON_CONFIGS = {"ProjectZomboid64.json", "ProjectZomboid64.site.json"};
    static final String[] BAT_LAUNCHERS = {
        "ProjectZomboid64.bat", "ProjectZomboid64ShowConsole.bat", "ProjectZomboidOpenGLDebug64.bat",
    };
    static final String BOOT_DIR = "pzfb";
    static final String SETUP_JAR = "pzfb-setup.jar";
    static final String BACKUP_SUFFIX = ".pzfb-backup";
    static final int MIN_JAVA = 25;

    static final int EXIT_OK = 0;
    static final int EXIT_USAGE = 2;
    static final int EXIT_NOT_PZ = 3;
    static final int EXIT_JAVA = 4;
    static final int EXIT_SELFTEST = 5;
    static final int EXIT_CONFIG = 6;
    static final int EXIT_WRITE = 7;
    static final int EXIT_COPY = 8;

    /** A failure with an exit code and a message meant for the player. */
    static final class SetupException extends Exception {
        private static final long serialVersionUID = 1L;
        final int code;
        SetupException(int code, String msg) {
            super(msg);
            this.code = code;
        }
    }

    /** One planned file change. */
    static final class Edit {
        final Path file;
        final byte[] before;
        final byte[] after;
        final boolean clean; // the file had no PZFB changes before (its backup may be refreshed)
        Edit(Path file, byte[] before, byte[] after, boolean clean) {
            this.file = file;
            this.before = before;
            this.after = after;
            this.clean = clean;
        }
        boolean changes() { return !Arrays.equals(before, after); }
    }

    private Setup() {}

    public static void main(String[] args) {
        int rc;
        try {
            rc = run(args);
        } catch (SetupException e) {
            System.out.println();
            System.out.println("ERROR: " + e.getMessage());
            rc = e.code;
        } catch (Throwable t) {
            System.out.println();
            System.out.println("ERROR: unexpected problem: " + t);
            t.printStackTrace(System.out);
            rc = 1;
        }
        System.out.flush();
        System.exit(rc);
    }

    static int run(String[] args) throws Exception {
        String cmd = null;
        Path game = Paths.get("").toAbsolutePath();
        boolean selfTest = true;
        for (int k = 0; k < args.length; k++) {
            String a = args[k];
            if (a.equals("--game") && k + 1 < args.length) {
                game = Paths.get(args[++k]).toAbsolutePath();
            } else if (a.equals("--no-selftest")) {
                selfTest = false;
            } else if (cmd == null && !a.startsWith("--")) {
                cmd = a;
            } else {
                throw new SetupException(EXIT_USAGE, "unknown argument " + a + "\n" + usage());
            }
        }
        if (cmd == null) {
            System.out.println(usage());
            return EXIT_USAGE;
        }
        game = game.normalize();
        switch (cmd) {
            case "install": return install(game, selfTest);
            case "uninstall": return uninstall(game);
            case "status": return status(game);
            default: throw new SetupException(EXIT_USAGE, "unknown command " + cmd + "\n" + usage());
        }
    }

    static String usage() {
        return "PZFB " + Boot.version() + " setup. Run it from the Project Zomboid install folder with PZ's own Java:\n"
             + "  jre64/bin/java -cp pzfb/" + SETUP_JAR + " pzfb.Setup install|uninstall|status [--game DIR]";
    }

    static void say(String s) {
        System.out.println(s);
    }

    // ================================================================== install

    static int install(Path game, boolean selfTest) throws Exception {
        String version = Boot.version();
        say("PZFB " + version + " installer");
        say("Project Zomboid folder: " + game);
        Path gameJar = game.resolve("projectzomboid.jar");
        if (!Files.isRegularFile(gameJar)) {
            throw new SetupException(EXIT_NOT_PZ, "projectzomboid.jar is not in " + game
                    + "\nRun the installer from the Project Zomboid install folder.");
        }
        int feature = Runtime.version().feature();
        say("Project Zomboid's Java: " + Runtime.version());
        if (feature < MIN_JAVA) {
            throw new SetupException(EXIT_JAVA, "this Project Zomboid build runs Java " + feature + ". PZFB " + version
                    + " needs Java " + MIN_JAVA + " or newer (current Build 42). Update Project Zomboid. Nothing was changed.");
        }
        if (version.equals("?")) {
            throw new SetupException(EXIT_COPY, "this installer was not started from the PZFB jar (no version information).");
        }
        boolean signed = isSigned(gameJar);
        say("Game jar: " + (signed ? "signed (PZ 42.22 or newer)" : "not signed"));

        // 1. The loader jar, under a per-version name.
        Path bootDir = game.resolve(BOOT_DIR);
        String jarName = "pzfb-boot-" + version.replaceAll("[^0-9A-Za-z.\\-]", "_") + ".jar";
        String jarRel = BOOT_DIR + "/" + jarName;
        Path bootJar = bootDir.resolve(jarName);
        Path self = selfJar();
        if (self == null) {
            throw new SetupException(EXIT_COPY, "cannot locate the PZFB jar this installer runs from.");
        }
        Files.createDirectories(bootDir);
        copyInto(self, bootJar);

        // 2. Plan every launcher change in memory.
        List<Edit> edits = new ArrayList<>();
        String nextMain = null;
        List<String> classpath = null;
        boolean anyJson = false;
        for (String name : JSON_CONFIGS) {
            Path f = game.resolve(name);
            if (!Files.isRegularFile(f)) continue;
            anyJson = true;
            JsonPlan plan = planJson(f, jarRel, true, null);
            edits.add(plan.edit);
            if (nextMain == null && plan.originalMain != null) nextMain = plan.originalMain;
            // The launcher reads ProjectZomboid64.site.json instead of ProjectZomboid64.json when it exists.
            classpath = plan.classpath;
        }
        if (!anyJson) {
            throw new SetupException(EXIT_CONFIG, "ProjectZomboid64.json is not in " + game + ". PZFB installs on the"
                    + " Windows and Linux Steam versions of Project Zomboid (macOS is not supported). Nothing was changed.");
        }
        List<String> skipped = new ArrayList<>();
        for (String name : BAT_LAUNCHERS) {
            Path f = game.resolve(name);
            if (!Files.isRegularFile(f)) continue;
            BatPlan bp = planBat(f, jarRel, true);
            if (bp.problem != null) {
                skipped.add(name + " (" + bp.problem + ")");
            } else {
                edits.add(bp.edit);
            }
        }
        if (nextMain == null) nextMain = existingNextMain(bootDir);

        // 3. Self-test against the real game jar before touching anything.
        if (selfTest) {
            say("Self-test: starting Project Zomboid's Java once with PZFB's loader...");
            String result = selfTest(game, classpath);
            if (!result.startsWith("PZFB-BOOT-DRYRUN OK")) {
                int removed = signed ? removeLooseClasses(game) : 0;
                throw new SetupException(EXIT_SELFTEST, "the self-test failed:\n  " + result
                        + "\nThe launcher files were NOT changed."
                        + (removed > 0 ? "\n(" + removed + " old loose PZFB class file(s) were removed from zombie/core:"
                            + " on this game version they stop Project Zomboid from starting.)" : ""));
            }
            say("  " + result);
        }

        // 4. Write: boot.properties first (the loader reads it), then the launchers as one transaction.
        writeBootProperties(bootDir, nextMain, version);
        applyEdits(edits);
        for (Edit e : edits) {
            say((e.changes() ? "Updated: " : "Already set up: ") + game.relativize(e.file));
        }
        for (String s : skipped) {
            say("Left unchanged: " + s);
        }

        // 5. Cleanup that only helps once the launchers point at the loader.
        removeLooseClasses(game);
        cleanupOldJars(bootDir, jarName);
        // An old loader report (e.g. a failure before this install) would only mislead PZFB's setup panel;
        // the loader writes a new one at the next game start.
        try {
            Files.deleteIfExists(Boot.zomboidDir(new String[0]).resolve("Lua").resolve(Boot.STATUS_FILE));
        } catch (Throwable ignore) {
            // diagnostics only
        }

        say("");
        say("PZFB's loader is installed: " + jarRel);
        say("Project Zomboid's version line will show \"classpath=1\" (PZFB's loader jar). That is expected.");
        if (!skipped.isEmpty()) {
            say("The launcher files listed as \"Left unchanged\" have an unexpected layout; starting PZ through them"
                    + " runs it without PZFB. The normal Play button is not affected.");
        }
        return EXIT_OK;
    }

    // ================================================================== uninstall

    static int uninstall(Path game) throws Exception {
        say("PZFB " + Boot.version() + " uninstaller");
        say("Project Zomboid folder: " + game);
        if (!Files.isRegularFile(game.resolve("projectzomboid.jar"))) {
            throw new SetupException(EXIT_NOT_PZ, "projectzomboid.jar is not in " + game
                    + "\nRun the uninstaller from the Project Zomboid install folder.");
        }
        Path bootDir = game.resolve(BOOT_DIR);
        String restoreMain = existingNextMain(bootDir).replace('.', '/');
        List<Edit> edits = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        for (String name : JSON_CONFIGS) {
            Path f = game.resolve(name);
            if (!Files.isRegularFile(f)) continue;
            try {
                edits.add(planJson(f, null, false, restoreMain).edit);
            } catch (SetupException e) {
                problems.add(e.getMessage());
            }
        }
        for (String name : BAT_LAUNCHERS) {
            Path f = game.resolve(name);
            if (!Files.isRegularFile(f)) continue;
            BatPlan bp = planBat(f, null, false);
            if (bp.edit != null) edits.add(bp.edit);
        }
        applyEdits(edits);
        for (Edit e : edits) {
            if (e.changes()) say("Restored: " + game.relativize(e.file));
            // The backup is only kept while it still differs from the restored file.
            Path backup = e.file.resolveSibling(e.file.getFileName() + BACKUP_SUFFIX);
            try {
                if (Files.isRegularFile(backup) && Arrays.equals(Files.readAllBytes(backup), Files.readAllBytes(e.file))) {
                    deleteQuietly(backup);
                }
            } catch (IOException ignore) {
                // keep the backup
            }
        }
        if (!problems.isEmpty()) {
            for (String p : problems) say("WARNING: " + p);
        }

        removeLooseClasses(game);
        int left = 0;
        Path running = selfJar();
        if (Files.isDirectory(bootDir)) {
            List<Path> files = list(bootDir);
            for (Path f : files) {
                String n = f.getFileName().toString();
                boolean ours = n.equals(Boot.PROPERTIES_FILE) || n.equals(SETUP_JAR)
                        || (n.startsWith("pzfb-boot") && n.endsWith(".jar")) || n.endsWith(".pzfb-tmp");
                if (!ours) continue;
                if (running != null && f.toAbsolutePath().normalize().equals(running.toAbsolutePath().normalize())) {
                    left++;
                    continue;
                }
                if (!deleteQuietly(f)) {
                    say("Could not delete " + game.relativize(f) + " (in use? close Project Zomboid).");
                    left++;
                }
            }
            if (left == 0) deleteQuietly(bootDir);
        }
        try {
            Files.deleteIfExists(Boot.zomboidDir(new String[0]).resolve("Lua").resolve(Boot.STATUS_FILE));
        } catch (Throwable ignore) {
            // status file is only diagnostics
        }
        say("");
        say("PZFB is uninstalled. Project Zomboid starts without it from now on.");
        if (left > 0) say("You can delete the folder " + bootDir + " once Project Zomboid is closed.");
        return problems.isEmpty() ? EXIT_OK : EXIT_CONFIG;
    }

    // ================================================================== status

    static int status(Path game) throws Exception {
        say("PZFB " + Boot.version() + " status");
        say("Project Zomboid folder: " + game);
        Path gameJar = game.resolve("projectzomboid.jar");
        say("projectzomboid.jar: " + (Files.isRegularFile(gameJar) ? (isSigned(gameJar) ? "signed" : "not signed") : "MISSING"));
        say("Java running this: " + Runtime.version());
        for (String name : JSON_CONFIGS) {
            Path f = game.resolve(name);
            if (!Files.isRegularFile(f)) continue;
            try {
                Map<String, Object> m = asObject(Json.parse(read(f)), name);
                say(name + ": mainClass=" + m.get("mainClass") + " classpath=" + Json.write(m.get("classpath"), " ").replace("\t", ""));
            } catch (Exception e) {
                say(name + ": unreadable (" + e.getMessage() + ")");
            }
        }
        for (String name : BAT_LAUNCHERS) {
            Path f = game.resolve(name);
            if (!Files.isRegularFile(f)) continue;
            String text = new String(Files.readAllBytes(f), StandardCharsets.ISO_8859_1);
            say(name + ": " + (text.contains(OUR_MAIN_DOTS) ? "starts PZFB's loader" : "unchanged"));
        }
        Path core = game.resolve("zombie").resolve("core");
        int loose = 0;
        if (Files.isDirectory(core)) {
            for (Path f : list(core)) if (isLooseColor(f.getFileName().toString())) loose++;
        }
        say("Loose zombie/core/Color*.class files: " + loose);
        Path bootDir = game.resolve(BOOT_DIR);
        if (Files.isDirectory(bootDir)) {
            for (Path f : list(bootDir)) say("pzfb/" + f.getFileName());
            say("next.main: " + existingNextMain(bootDir));
        } else {
            say("pzfb folder: none");
        }
        Path st = Boot.zomboidDir(new String[0]).resolve("Lua").resolve(Boot.STATUS_FILE);
        if (Files.isRegularFile(st)) {
            say("Last loader report (" + st + "):");
            for (String line : read(st).split("\\r?\\n")) if (!line.startsWith("#")) say("  " + line);
        }
        return EXIT_OK;
    }

    // ================================================================== launcher JSON

    static final class JsonPlan {
        Edit edit;
        String originalMain;        // dotted main class found before the change (install), or null if it was ours
        List<String> classpath;     // class path after the change
    }

    /**
     * install (jarRel != null): mainClass -> pzfb/Boot, our jar appended to classpath, any older PZFB jar
     * entry removed. uninstall (jarRel == null): mainClass pzfb/Boot -> restoreMain, our entries removed.
     * Every other key, value and the key order are kept; the JSON is parsed and re-checked first.
     */
    static JsonPlan planJson(Path f, String jarRel, boolean install, String restoreMain) throws Exception {
        String name = f.getFileName().toString();
        byte[] raw = Files.readAllBytes(f);
        String text = new String(raw, StandardCharsets.UTF_8);
        Map<String, Object> m;
        try {
            m = asObject(Json.parse(text), name);
        } catch (Json.ParseException e) {
            throw new SetupException(EXIT_CONFIG, name + " is not valid JSON (" + e.getMessage() + "). PZFB left it"
                    + " unchanged. Steam -> Project Zomboid -> Properties -> Installed Files -> \"Verify integrity of"
                    + " game files\" restores it.");
        }
        Object mc = m.get("mainClass");
        Object cp = m.get("classpath");
        if (!(mc instanceof String) || !(cp instanceof List)) {
            throw new SetupException(EXIT_CONFIG, name + " has no \"mainClass\"/\"classpath\" - not a Project Zomboid"
                    + " launcher file PZFB understands. Nothing was changed.");
        }
        List<String> oldCp = new ArrayList<>();
        for (Object o : (List<?>) cp) {
            if (!(o instanceof String)) {
                throw new SetupException(EXIT_CONFIG, name + ": \"classpath\" holds a non-string entry. Nothing was changed.");
            }
            oldCp.add((String) o);
        }
        String main = (String) mc;
        boolean clean = !main.equals(OUR_MAIN);
        JsonPlan plan = new JsonPlan();
        List<String> newCp = new ArrayList<>();
        for (String e : oldCp) if (!isOurJar(e)) newCp.add(e);
        if (install) {
            if (main.equals(SERVER_MAIN)) {
                throw new SetupException(EXIT_CONFIG, name + " starts a dedicated server (zombie/network/GameServer)."
                        + " PZFB is for the game client only. Nothing was changed.");
            }
            if (!main.equals(OUR_MAIN)) {
                String dotted = main.replace('/', '.');
                if (!Boot.isClassName(dotted)) {
                    throw new SetupException(EXIT_CONFIG, name + ": unexpected mainClass \"" + main + "\". Nothing was changed.");
                }
                if (!main.equals(GAME_MAIN)) {
                    say("Note: " + name + " starts \"" + main + "\" instead of the game's usual main class (another"
                            + " tool changed it?). PZFB's loader will start that class after loading PZFB.");
                }
                plan.originalMain = dotted;
            }
            m.put("mainClass", OUR_MAIN);
            newCp.add(jarRel);
        } else if (main.equals(OUR_MAIN)) {
            m.put("mainClass", restoreMain == null ? GAME_MAIN : restoreMain);
        }
        m.put("classpath", new ArrayList<Object>(newCp));
        plan.classpath = newCp;

        boolean bom = text.startsWith("﻿");
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        String out = (bom ? "﻿" : "") + Json.write(m, nl) + (text.endsWith("\n") ? nl : "");

        // Re-parse what will be written and compare it with what was read.
        Map<String, Object> check = asObject(Json.parse(out), name);
        Map<String, Object> original = asObject(Json.parse(text), name);
        if (!check.keySet().equals(original.keySet())) {
            throw new SetupException(EXIT_CONFIG, name + ": internal check failed (keys changed). Nothing was changed.");
        }
        for (String k : original.keySet()) {
            if (k.equals("mainClass") || k.equals("classpath")) continue;
            if (!Json.write(original.get(k), "\n").equals(Json.write(check.get(k), "\n"))) {
                throw new SetupException(EXIT_CONFIG, name + ": internal check failed (\"" + k + "\" changed). Nothing was changed.");
            }
        }
        if (install && (!OUR_MAIN.equals(check.get("mainClass")) || !((List<?>) check.get("classpath")).contains(jarRel))) {
            throw new SetupException(EXIT_CONFIG, name + ": internal check failed. Nothing was changed.");
        }
        plan.edit = new Edit(f, raw, out.getBytes(StandardCharsets.UTF_8), clean);
        return plan;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> asObject(Object o, String name) throws SetupException {
        if (!(o instanceof Map)) {
            throw new SetupException(EXIT_CONFIG, name + " is not a JSON object. Nothing was changed.");
        }
        return (Map<String, Object>) o;
    }

    /** pzfb/pzfb-boot*.jar in any spelling ("./", backslashes, quotes, case). */
    static boolean isOurJar(String entry) {
        String e = entry.trim();
        if (e.length() >= 2 && e.startsWith("\"") && e.endsWith("\"")) e = e.substring(1, e.length() - 1);
        e = e.replace('\\', '/').toLowerCase(java.util.Locale.ROOT);
        while (e.startsWith("./")) e = e.substring(2);
        return e.startsWith("pzfb/pzfb-boot") && e.endsWith(".jar") && e.indexOf('/', 5) < 0;
    }

    // ================================================================== Windows .bat launchers

    // SET PZ_CLASSPATH=./;projectzomboid.jar    (also: set "PZ_CLASSPATH=...", @SET ...)
    static final Pattern SET_CP = Pattern.compile("(?i)^(\\s*@?set\\s+\"?)(PZ_CLASSPATH)=([^\"]*)(\"?\\s*)$");
    // ... -cp %PZ_CLASSPATH% zombie.gameStates.MainScreenState %1 %2
    static final Pattern JAVA_MAIN = Pattern.compile(
            "(?i)(-cp\\s+\"?%PZ_CLASSPATH%\"?\\s+)(zombie\\.gameStates\\.MainScreenState|pzfb\\.Boot)(?=\\s|$)");

    static final class BatPlan {
        Edit edit;
        String problem; // install only: why the file is left alone
    }

    /**
     * Text edit of a Windows launcher .bat, done on the raw bytes (ISO-8859-1 maps every byte to one
     * char, so non-ASCII bytes and the original line endings survive unchanged).
     */
    static BatPlan planBat(Path f, String jarRel, boolean install) throws IOException {
        byte[] raw = Files.readAllBytes(f);
        String text = new String(raw, StandardCharsets.ISO_8859_1);
        StringBuilder out = new StringBuilder(text.length() + 64);
        int setLines = 0, javaLines = 0, firstSet = -1, firstJava = -1, lineNo = 0;
        int pos = 0;
        while (pos < text.length()) {
            int end = pos;
            while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r') end++;
            int eol = end;
            if (eol < text.length() && text.charAt(eol) == '\r') eol++;
            if (eol < text.length() && text.charAt(eol) == '\n') eol++;
            String content = text.substring(pos, end);
            String terminator = text.substring(end, eol);

            Matcher sm = SET_CP.matcher(content);
            if (sm.matches()) {
                String value = rebuildBatClasspath(sm.group(3), install ? jarRel : null);
                content = sm.group(1) + sm.group(2) + "=" + value + sm.group(4);
                setLines++;
                if (firstSet < 0) firstSet = lineNo;
            } else {
                Matcher jm = JAVA_MAIN.matcher(content);
                StringBuffer sb = new StringBuffer();
                boolean found = false;
                while (jm.find()) {
                    found = true;
                    jm.appendReplacement(sb, Matcher.quoteReplacement(jm.group(1)
                            + (install ? OUR_MAIN_DOTS : "zombie.gameStates.MainScreenState")));
                }
                jm.appendTail(sb);
                if (found) {
                    content = sb.toString();
                    javaLines++;
                    if (firstJava < 0) firstJava = lineNo;
                }
            }
            out.append(content).append(terminator);
            pos = eol;
            lineNo++;
        }
        BatPlan plan = new BatPlan();
        if (install) {
            if (setLines == 0 || javaLines == 0) {
                plan.problem = "no \"SET PZ_CLASSPATH=\" line or no \"-cp %PZ_CLASSPATH% zombie.gameStates.MainScreenState\"";
                return plan;
            }
            if (firstSet > firstJava) {
                plan.problem = "PZ_CLASSPATH is set after the java line";
                return plan;
            }
        }
        plan.edit = new Edit(f, raw, out.toString().getBytes(StandardCharsets.ISO_8859_1),
                !text.contains(OUR_MAIN_DOTS));
        return plan;
    }

    /** Drop PZFB jar entries from a ';' list, then append jarRel (install). Empty entries are kept as they were. */
    static String rebuildBatClasspath(String value, String jarRel) {
        if (jarRel != null) {
            // Trailing blanks of an unquoted SET belong to the value; never let them end up inside our entry.
            value = value.replaceAll("[ \\t]+$", "");
        }
        String[] parts = value.split(";", -1);
        List<String> keep = new ArrayList<>();
        for (String p : parts) if (!isOurJar(p) || p.trim().isEmpty()) keep.add(p);
        if (jarRel != null) {
            if (keep.size() > 1 && keep.get(keep.size() - 1).isEmpty()) {
                keep.add(keep.size() - 1, jarRel); // "a;b;" -> "a;b;jar;"
            } else {
                keep.add(jarRel);
            }
        }
        return String.join(";", keep);
    }

    // ================================================================== self-test

    /** Start PZ's Java with the launcher's class path and pzfb.Boot in dry-run mode; returns its result line. */
    static String selfTest(Path game, List<String> classpath) {
        try {
            boolean windows = File.separatorChar == '\\';
            Path java = Paths.get(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java");
            if (!Files.isRegularFile(java)) return "PZFB-BOOT-DRYRUN FAIL Java executable not found: " + java;
            List<String> cmd = new ArrayList<>();
            cmd.add(java.toString());
            cmd.add("-Dpzfb.boot.dryrun=1");
            cmd.add("-Djava.awt.headless=true");
            String cacheRoot = System.getProperty("deployment.user.cachedir"); // PZ's own user-folder override
            if (cacheRoot != null) cmd.add("-Ddeployment.user.cachedir=" + cacheRoot);
            cmd.add("-cp");
            cmd.add(String.join(File.pathSeparator, classpath));
            cmd.add(OUR_MAIN_DOTS);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(game.toFile());
            pb.redirectErrorStream(true);
            for (String v : new String[] {"_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH"}) {
                pb.environment().remove(v);
            }
            Process p = pb.start();
            p.getOutputStream().close();
            final StringBuilder output = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        synchronized (output) {
                            if (output.length() < 20000) output.append(line).append('\n');
                        }
                    }
                } catch (IOException ignore) {
                    // process ended
                }
            }, "pzfb-selftest-reader");
            reader.setDaemon(true);
            reader.start();
            if (!p.waitFor(120, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return "PZFB-BOOT-DRYRUN FAIL the test did not finish within 120 s";
            }
            reader.join(5000);
            String all;
            synchronized (output) {
                all = output.toString();
            }
            for (String line : all.split("\n")) {
                if (line.startsWith("PZFB-BOOT-DRYRUN")) return line.trim();
            }
            String tail = all.trim();
            if (tail.length() > 600) tail = tail.substring(tail.length() - 600);
            return "PZFB-BOOT-DRYRUN FAIL no result (exit " + p.exitValue() + "): " + tail.replace('\n', ' ');
        } catch (Throwable t) {
            return "PZFB-BOOT-DRYRUN FAIL could not run the test: " + t;
        }
    }

    // ================================================================== files

    static boolean isSigned(Path jar) {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            Enumeration<? extends ZipEntry> en = z.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName().toUpperCase(java.util.Locale.ROOT);
                if (n.startsWith("META-INF/") && n.endsWith(".SF") && n.indexOf('/', 9) < 0) return true;
            }
        } catch (IOException ignore) {
            // unreadable: treat as not signed; the self-test catches real problems
        }
        return false;
    }

    static Path selfJar() {
        try {
            URL where = Setup.class.getProtectionDomain().getCodeSource().getLocation();
            Path p = Paths.get(where.toURI());
            return Files.isRegularFile(p) ? p : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Copy the loader jar into place unless an identical file is already there. */
    static void copyInto(Path src, Path dst) throws Exception {
        byte[] data = Files.readAllBytes(src);
        if (Files.isRegularFile(dst) && Arrays.equals(data, Files.readAllBytes(dst))) return;
        if (src.toAbsolutePath().normalize().equals(dst.toAbsolutePath().normalize())) return;
        try {
            writeFile(dst, data);
        } catch (IOException e) {
            throw new SetupException(EXIT_COPY, "cannot write " + dst + " (" + e + "). If Project Zomboid is"
                    + " running, close it completely and run the installer again. Nothing else was changed.");
        }
    }

    static String existingNextMain(Path bootDir) {
        Path f = bootDir.resolve(Boot.PROPERTIES_FILE);
        if (Files.isRegularFile(f)) {
            try {
                Properties p = new Properties();
                try (java.io.InputStream in = Files.newInputStream(f)) {
                    p.load(in);
                }
                String n = p.getProperty("next.main", "").trim();
                if (Boot.isClassName(n) && !n.startsWith("pzfb.")) return n;
            } catch (IOException ignore) {
                // fall back to the default
            }
        }
        return Boot.GAME_MAIN;
    }

    static void writeBootProperties(Path bootDir, String nextMain, String version) throws Exception {
        String text = "# PZFB loader settings, written by pzfb.Setup " + version + ".\n"
                + "# next.main = the class the loader starts after loading PZFB (the game's own main class).\n"
                + "next.main=" + nextMain + "\n";
        try {
            writeFile(bootDir.resolve(Boot.PROPERTIES_FILE), text.getBytes(StandardCharsets.ISO_8859_1));
        } catch (IOException e) {
            throw new SetupException(EXIT_WRITE, "cannot write " + bootDir.resolve(Boot.PROPERTIES_FILE) + " (" + e
                    + "). Nothing else was changed.");
        }
    }

    /** Write all changed files; on any failure restore the ones already written and stop. */
    static void applyEdits(List<Edit> edits) throws Exception {
        List<Edit> done = new ArrayList<>();
        for (Edit e : edits) {
            if (!e.changes()) continue;
            try {
                Path backup = e.file.resolveSibling(e.file.getFileName() + BACKUP_SUFFIX);
                if (e.clean || !Files.exists(backup)) {
                    writeFile(backup, e.before);
                }
                writeFile(e.file, e.after);
                if (!Arrays.equals(Files.readAllBytes(e.file), e.after)) {
                    throw new IOException("read-back mismatch");
                }
                done.add(e);
            } catch (IOException ex) {
                for (int k = done.size() - 1; k >= 0; k--) {
                    try {
                        writeFile(done.get(k).file, done.get(k).before);
                    } catch (IOException ignore) {
                        // best effort
                    }
                }
                throw new SetupException(EXIT_WRITE, "cannot write " + e.file + " (" + ex + "). Files already changed"
                        + " were put back. Close Project Zomboid, make sure the game folder is writable, and try again.");
            }
        }
    }

    /**
     * Replace a file's content. Tries write-to-temp + atomic rename first; when the rename is refused
     * (Windows: ProjectZomboid64.exe keeps its JSON open without delete sharing while the game runs, and
     * antivirus scanners briefly lock new files) it writes in place instead. Retries a few times.
     */
    static void writeFile(Path file, byte[] data) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 4; attempt++) {
            if (attempt > 0) {
                try {
                    Thread.sleep(400L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
            Path tmp = file.resolveSibling(file.getFileName() + ".pzfb-tmp");
            try {
                Files.write(tmp, data);
                try {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    return;
                } catch (IOException renameRefused) {
                    if (!Files.exists(file)) throw renameRefused;
                    try (FileChannel ch = FileChannel.open(file, StandardOpenOption.WRITE)) {
                        ByteBuffer b = ByteBuffer.wrap(data);
                        while (b.hasRemaining()) ch.write(b, b.position());
                        ch.truncate(data.length);
                        ch.force(true);
                    }
                    Files.deleteIfExists(tmp);
                    return;
                }
            } catch (IOException e) {
                last = e;
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignore) {
                    // leftover tmp is harmless
                }
            }
        }
        throw last;
    }

    static boolean isLooseColor(String name) {
        return name.equals("Color.class") || (name.startsWith("Color$") && name.endsWith(".class"));
    }

    /** Delete <game>/zombie/core/Color*.class (PZFB 1.0-1.8 installs); returns how many were removed. */
    static int removeLooseClasses(Path game) {
        Path core = game.resolve("zombie").resolve("core");
        if (!Files.isDirectory(core)) return 0;
        int removed = 0;
        try {
            for (Path f : list(core)) {
                if (!isLooseColor(f.getFileName().toString())) continue;
                if (deleteQuietly(f)) {
                    removed++;
                } else {
                    say("WARNING: could not delete " + game.relativize(f) + ". Delete it by hand: on Project Zomboid"
                            + " 42.22 and newer it stops the game from starting.");
                }
            }
        } catch (IOException e) {
            say("WARNING: cannot list " + core + ": " + e);
        }
        if (removed > 0) {
            say("Removed " + removed + " old loose class file(s) from zombie/core (PZFB 1.8 and older installs).");
        }
        // Only remove the folders if they are empty now (other mods may keep files there).
        try { Files.deleteIfExists(core); } catch (IOException ignore) { /* not empty */ }
        try { Files.deleteIfExists(game.resolve("zombie")); } catch (IOException ignore) { /* not empty */ }
        return removed;
    }

    static void cleanupOldJars(Path bootDir, String keep) {
        try {
            for (Path f : list(bootDir)) {
                String n = f.getFileName().toString();
                if (n.equals(keep) || n.equals(SETUP_JAR)) continue;
                if ((n.startsWith("pzfb-boot") && n.endsWith(".jar")) || n.endsWith(".pzfb-tmp")) {
                    if (!deleteQuietly(f)) {
                        say("Note: " + n + " is in use and will be removed by the next install.");
                    }
                }
            }
        } catch (IOException ignore) {
            // cleanup only
        }
    }

    static boolean deleteQuietly(Path f) {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                Files.deleteIfExists(f);
                return true;
            } catch (IOException e) {
                try {
                    Thread.sleep(300);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    static List<Path> list(Path dir) throws IOException {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(dir)) {
            s.forEach(out::add);
        }
        out.sort(null);
        return out;
    }

    static String read(Path f) throws IOException {
        return new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
    }
}
