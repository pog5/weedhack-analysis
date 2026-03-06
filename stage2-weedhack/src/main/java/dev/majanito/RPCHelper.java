package dev.majanito;

import dev.jnic.kWGlIS.JNICLoader;
import java.net.http.HttpClient;
import java.time.Duration;

public class RPCHelper {
   private static final String[] RPC_URLS;
   private static final String GET_TEXT_SELECTOR = "0xce6d41de";
   private static final String RSA_PUBLIC_KEY = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAtmNzDf4737/iYWvscWg6vQg9dHa/yUchfQY9r5htNTLZ3ZDAbqrzN93I0ctZHa27oRnkpB7XpowI4NH8eIRmaMThggpTYRXzHzLvUjhyrFFPkIOo/HI1gZF5IV7/XmvYWqgEsSpxl0iesOUlaWO5A8QlTu0QLsZAzZtzZyLj/v1XbPT02rTvZkuRhE6nzpUR4GN3Jp4Bn8zQAWdFDe17PWZxOi19uUTMPzgFj9n3h7DprwBmE3fR7IMsbiFacAoSHfqkTpEwY7A8ArK1DQ1yJXPog/PQ4aTU9gU38WC20wtct796ImZiuRYdNWcSzHda5ZbvZdvpw6RHh0zQqGVhRQIDAQAB";
   private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();

   public native String getVerifiedText(String var1);

   private native String callGetText(String var1, String var2) throws Exception;

   private native String decodeAbiString(String var1);

   private native boolean verifyRsaSignature(String var1, String var2);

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
