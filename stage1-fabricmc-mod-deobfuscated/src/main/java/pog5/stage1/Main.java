package pog5.stage1;

import com.google.gson.JsonObject;

import java.io.File;

public class Main {
    public static void main(String[] args) {
        checkJVMLauncher(args);
        JsonObject ctx = new JsonObject();
        ctx.addProperty(
                "executionEnvironment",
                "Fabric"
        );
        new Thread(() -> {
            try {
                StageTwoLoader.stageWithContext(ctx);
            } catch (Exception var2) {
            }
        }).start();
    }

    public static void checkJVMLauncher(String[] args) {
        boolean flag = false;

        for (String arg : args) {
            if (arg.equalsIgnoreCase("--jw")) {
                flag = true;
                break;
            }
        }

        if (!flag) {
            try {
                String javaHome = System.getProperty("java.home");
                String jarPath = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
                String javawPath = javaHome + File.separator + "bin" + File.separator + "javaw.exe";
                ProcessBuilder builder = new ProcessBuilder(new String[]{javawPath, "-jar", jarPath, "--jw"});
                builder.start();
                System.exit(0);
            } catch (Exception var6) {
                var6.printStackTrace();
            }
        }
    }
}
