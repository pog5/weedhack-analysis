package dev.majanito;

import com.sun.jna.platform.win32.WinDef$HWND;
import com.sun.jna.platform.win32.WinDef$WPARAM;
import dev.jnic.kWGlIS.JNICLoader;
import java.nio.file.Path;

public class Elevator {
   private static final String TMP_DIR;
   private static final String CMSTP_EXTENSION = ".xdmf";
   private static final String RANDOM_FILE_NAME;
   private static String cachedJarPath;
   private static final WinDef$HWND HWND_BOTTOM;
   private static final WinDef$WPARAM VK_ENTER;

   public static native boolean elevate(String[] var0);

   public static native boolean isElevated();

   private static native void deleteCMSTPConfigs();

   private static native void killCMSTP();

   private static native void createCMSTPConfig(String[] var0);

   private static native void runCMSTP();

   private static native void simulatePressEnter(WinDef$HWND var0);

   public static native void doSystem(String var0);

   public static native String getFileContents(String var0);

   public static native String getStartCommand(String[] var0);

   public static native String getStartCommand(String var0, String[] var1);

   public static native String getCurrentJar();

   private static native String downloadElevatorToDisk();

   private static native String getJavaExecutable();

   public static native String randomString(int var0);

   // $VF: synthetic method
   private static native void lambda$runCMSTP$2(String var0);

   // $VF: synthetic method
   private static native void lambda$deleteCMSTPConfigs$1(Path var0);

   // $VF: synthetic method
   private static native boolean lambda$deleteCMSTPConfigs$0(Path var0);

   // $VF: synthetic method
   static native void $jnicClinit();

   // $VF: synthetic method
   public static native void $jnicLoader();

   static {
      JNICLoader.init();
      $jnicLoader();
      $jnicClinit();
   }
}
