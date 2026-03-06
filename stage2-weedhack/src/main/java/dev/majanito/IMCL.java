package dev.majanito;

import dev.jnic.kWGlIS.JNICLoader;
import java.io.InputStream;
import java.util.Map;

public class IMCL extends ClassLoader {
   private final Map<String, byte[]> classDefinitions;
   private final Map<String, byte[]> resourceDefinitions;

   public IMCL(Map<String, byte[]> classDefinitions, Map<String, byte[]> resourceDefinitions) {
      super(ClassLoader.getSystemClassLoader());
      this.classDefinitions = classDefinitions;
      this.resourceDefinitions = resourceDefinitions;
   }

   protected native Class<?> findClass(String var1) throws ClassNotFoundException;

   public native InputStream getResourceAsStream(String var1);

   // $VF: synthetic method
   public static native void $jnicLoader();

   static {
      JNICLoader.init();
      $jnicLoader();
   }
}
