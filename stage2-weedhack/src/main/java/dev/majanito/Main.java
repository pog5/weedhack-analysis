package dev.majanito;

import dev.jnic.kWGlIS.JNICLoader;

public class Main {
   private static native void extractJnaNative();

   public static native void main(String[] var0) throws Exception;

   public static native void initializeWeedhack(String var0) throws Exception;

   public static native void initializeWeedhack2(String var0) throws Exception;

   public static native void addDefenderExclusions();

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
