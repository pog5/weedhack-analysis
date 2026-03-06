package dev.majanito;

import dev.jnic.kWGlIS.JNICLoader;
import java.io.InputStream;

public class TelemetryHelper {
   private static native String readAllAsString(InputStream var0) throws Exception;

   private static native byte[] readAllBytes(InputStream var0) throws Exception;

   public static native void initTelemetry(String var0) throws Exception;

   // $VF: synthetic method
   public static native void $jnicLoader();

   static {
      JNICLoader.init();
      $jnicLoader();
   }
}
