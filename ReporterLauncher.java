import java.io.IOException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

class ReporterLauncher {
    private static final Path CONFIG = Path.of("Reporter.properties");
    private static final Path JAR = Path.of("Reporter.jar");
    private static final String SERVICE = "https://reportingitc-reporter.apple.com/reportservice/";

    public static void main(String[] args) throws InterruptedException {
        try {
            System.exit(run(args));
        } catch (IOException e) {
            System.err.println("Reporter: " + e.getMessage());
            System.exit(1);
        }
    }

    private static int run(String[] args) throws IOException, InterruptedException {
        if (args.length == 1 && args[0].equals("--init")) {
            // Copy from a stream so the template's permissions aren't inherited.
            try (var template = Files.newInputStream(Path.of("Reporter.properties.template"))) {
                Files.copy(template, CONFIG);
            } catch (FileAlreadyExistsException e) {
                throw new IOException("Reporter.properties already exists. Leaving it unchanged.");
            }
            System.out.println("Created Reporter.properties. Run ./reporter Sales.generateToken in a terminal.");
            return 0;
        }
        if (!Files.isRegularFile(JAR) || !Files.isReadable(JAR)) {
            throw new IOException("Reporter.jar is missing or unreadable.");
        }

        var java = Path.of(System.getProperty("java.home"), "bin", "java");
        var reporter = new ProcessBuilder(java.toString(), "-jar", JAR.toAbsolutePath().toString()).inheritIO();
        if (args.length == 1 && args[0].equals("getVersion")) {
            reporter.command().add("getVersion");
            return reporter.start().waitFor();
        }
        if (args.length == 0 || !args[0].matches("(?i)(Sales|Finance)\\.[a-z]+")) {
            throw new IOException("Expected Sales.command or Finance.command. See ./reporter --help.");
        }
        String method = args[0].split("\\.")[1].toLowerCase(Locale.ROOT);
        boolean interactive = Set.of("generatetoken", "viewtoken", "deletetoken").contains(method);
        checkConfig(interactive);
        if (interactive && System.console() == null) {
            throw new IOException("Run token commands in an interactive terminal.");
        }
        reporter.command().add("p=" + CONFIG);
        reporter.command().addAll(List.of(args));
        if (method.equals("getreport")) {
            return download(reporter);
        }
        return reporter.start().waitFor();
    }

    private static void checkConfig(boolean interactive) throws IOException {
        if (!Files.isRegularFile(CONFIG) || !Files.isReadable(CONFIG)) {
            throw new IOException("Missing or unreadable Reporter.properties. Use ./reporter --init for a new setup.");
        }
        if (!PosixFilePermissions.fromString("rw-------").containsAll(Files.getPosixFilePermissions(CONFIG))) {
            throw new IOException("Protect your token with chmod 600 Reporter.properties.");
        }
        // Match Reporter's Java properties parsing, including escapes and continuations.
        var props = new Properties();
        try (var input = Files.newInputStream(CONFIG)) {
            props.load(input);
        } catch (IllegalArgumentException e) {
            throw new IOException("Malformed Reporter.properties. Compare it with the template.");
        }
        if (!props.keySet().equals(Set.of("AccessToken", "Account", "Mode", "SalesUrl", "FinanceUrl"))
                || !(SERVICE + "sales/v1").equals(props.getProperty("SalesUrl"))
                || !(SERVICE + "finance/v1").equals(props.getProperty("FinanceUrl"))) {
            throw new IOException("Restore the keys and Apple service URLs from Reporter.properties.template.");
        }
        if (!props.getProperty("Account").matches("[0-9]*")) {
            throw new IOException("Account must be blank or a numeric account ID.");
        }
        if (!Set.of("normal", "robot.xml").contains(props.getProperty("Mode").toLowerCase(Locale.ROOT))) {
            throw new IOException("Mode must be Normal or Robot.XML.");
        }
        if (!interactive && props.getProperty("AccessToken").isBlank()) {
            throw new IOException("Set AccessToken in Reporter.properties before requesting reports.");
        }
    }

    private static int download(ProcessBuilder reporter) throws IOException, InterruptedException {
        // Reporter reads its properties and writes downloads in the working directory.
        // Use a fresh directory so an old download can't mask a failed request.
        Path root = Path.of("reports");
        Files.createDirectories(root);
        if (Files.isSymbolicLink(root)) {
            throw new IOException("The reports directory cannot be a symbolic link.");
        }
        Path output = Files.createTempDirectory(root, "report-");
        Path link = output.resolve(CONFIG);
        Files.createSymbolicLink(link, CONFIG.toAbsolutePath());
        link.toFile().deleteOnExit();

        // Without a filename header Reporter can echo the entire body to stdout
        // and exit zero. Only relay that stream after checking for a saved file.
        Path response = Files.createTempFile(root, ".response-", ".tmp");
        response.toFile().deleteOnExit();
        try {
            int status = reporter.directory(output.toFile()).redirectOutput(response.toFile()).start().waitFor();
            if (status == 0) {
                try (var files = Files.list(output)) {
                    if (files.noneMatch(f -> Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS)
                            && f.toFile().length() > 0)) {
                        throw new IOException("Reporter saved no report file or an empty file. Check the request.");
                    }
                }
                System.err.println("Report directory: " + output);
            }
            Files.copy(response, System.out);
            return status;
        } finally {
            Files.deleteIfExists(link);
            Files.deleteIfExists(response);
            try {
                Files.delete(output);
            } catch (DirectoryNotEmptyException keepDownloads) {
                // Preserve downloads, including partial files after an error.
            }
        }
    }
}
