import java.nio.file.Files;
import java.nio.file.Path;

// Used in place of Reporter.jar for every command that could contact Apple.
class FakeReporter {
    public static void main(String[] args) throws Exception {
        if (!args[0].startsWith("p=") || !Files.isReadable(Path.of(args[0].substring(2)))) {
            throw new AssertionError("Missing configuration in working directory");
        }
        if (System.getProperty("java.security.properties") != null) {
            throw new AssertionError("Unexpected security override");
        }
        if (args[1].equals("Sales.getReport")) {
            switch (args[2]) {
                case "success" -> Files.writeString(Path.of("sample.gz"), "report");
                case "missing" -> System.out.println("private response body");
                case "empty" -> Files.createFile(Path.of("sample.gz"));
                case "error" -> {
                    System.out.println("service unavailable");
                    System.exit(47);
                }
                default -> throw new AssertionError("Unknown test case");
            }
        } else {
            for (int i = 1; i < args.length; i++) System.out.println(args[i]);
        }
    }
}
