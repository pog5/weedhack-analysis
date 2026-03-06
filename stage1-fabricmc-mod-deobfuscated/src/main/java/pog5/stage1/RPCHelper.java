package pog5.stage1;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;

public class RPCHelper {
    private static final String[] CLIENTS = new String[]{
        "https://eth.llamarpc.com",
        "https://eth.api.onfinality.io/public",
        "https://rpc.eth.gateway.fm",
        "https://ethereum-rpc.publicnode.com",
        "https://eth.rpc.blxrbdn.com",
        "https://ethereum.rpc.subquery.network/public",
        "https://ethereum-json-rpc.stakely.io",
        "https://ethereum-public.nodies.app",
        "https://core.gashawk.io/rpc",
        "https://mainnet.gateway.tenderly.co",
        "https://ethereum-mainnet.gateway.tatum.io",
        "https://eth1.lava.build",
        "https://eth.meowrpc.com",
        "https://public-eth.nownodes.io",
        "https://rpc.mevblocker.io/fast",
        "https://rpc.mevblocker.io/noreverts",
        "https://rpc.mevblocker.io/fullprivacy",
        "https://eth-mainnet.nodereal.io/v1/1659dfb40aa24bbb8153a677b98064d7",
        "https://eth-mainnet.public.blastapi.io",
        "https://ethereum.public.blockpi.network/v1/rpc/public",
        "https://eth-mainnet.rpcfast.com?api_key=xbhWBI1Wkguk8SNMu1bvvLurPGLXmgwYeC4S6g2H7WdwFigZSmPWVZRxrskEQwIf",
        "https://eth.drpc.org",
        "https://eth.blockrazor.xyz",
        "https://rpc.flashbots.net/fast",
        "https://gateway.tenderly.co/public/mainnet",
        "https://rpc.flashbots.net",
        "https://rpc.fullsend.to",
        "https://eth.merkle.io",
        "https://api.zan.top/eth-mainnet",
        "https://rpc.mevblocker.io",
        "https://endpoints.omniatech.io/v1/eth/mainnet/public",
        "https://1rpc.io/eth"
    };
    private static final String MAGIC_STRING = "0xce6d41de";
    private static final String RSA_PUBLIC_KEY = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAtmNzDf4737/iYWvscWg6vQg9dHa/yUchfQY9r5htNTLZ3ZDAbqrzN93I0ctZHa27oRnkpB7XpowI4NH8eIRmaMThggpTYRXzHzLvUjhyrFFPkIOo/HI1gZF5IV7/XmvYWqgEsSpxl0iesOUlaWO5A8QlTu0QLsZAzZtzZyLj/v1XbPT02rTvZkuRhE6nzpUR4GN3Jp4Bn8zQAWdFDe17PWZxOi19uUTMPzgFj9n3h7DprwBmE3fR7IMsbiFacAoSHfqkTpEwY7A8ArK1DQ1yJXPog/PQ4aTU9gU38WC20wtct796ImZiuRYdNWcSzHda5ZbvZdvpw6RHh0zQqGVhRQIDAQAB";
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();

    public String getVerifiedText(String Address) {
        for (String Url : CLIENTS) {
            try {
                String message = this.callGetText(Url, Address);
                if (message.length() > 3) {
                    int sep = message.lastIndexOf(124);
                    if (sep != -1) {
                        String text = message.substring(0, sep);
                        String sig = message.substring(sep + 1);
                        if (this.verify(text, sig)) {
                            return text;
                        }
                    }
                }
            } catch (Exception _) {
            }
        }

        return null;
    }

    private String callGetText(String Url, String Address) throws Exception {
        String template = "{\"jsonrpc\":\"2.0\",\"method\":\"eth_call\",\"params\":[{\"to\":\"%s\",\"data\":\"%s\"},\"latest\"],\"id\":1}";
        String jsonBody = template.formatted(Address, MAGIC_STRING);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(Url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .timeout(Duration.ofSeconds(10L))
                .build();
        String body = this.client.send(request, HttpResponse.BodyHandlers.ofString()).body();
        int start = body.indexOf("\"result\":\"");
        if (start == -1) {
            throw new Exception("No result\"");
        } else {
            start += 10;
            return this.decode(body.substring(start, body.indexOf("\"", start)));
        }
    }

    private String decode(String hexData) {
        if (hexData != null && hexData.length() >= 130) {
            String data = hexData.startsWith("0x") ? hexData.substring(2) : hexData;
            int length = Integer.parseInt(data.substring(64, 128), 16);
            if (length == 0) {
                return "";
            } else {
                String hex = data.substring(128, Math.min(128 + length * 2, data.length()));
                StringBuilder result = new StringBuilder();

                for (int i = 0; i < hex.length() - 1; i += 2) {
                    int c = Integer.parseInt(hex.substring(i, i + 2), 16);
                    if (c != 0) {
                        result.append((char)c);
                    }
                }

                return result.toString();
            }
        } else {
            return "";
        }
    }

    private boolean verify(String text, String sign) {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(RSA_PUBLIC_KEY);
            PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(keyBytes));
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initVerify(publicKey);
            sig.update(text.getBytes());
            return sig.verify(Base64.getDecoder().decode(sign));
        } catch (Exception var6) {
            return false;
        }
    }
}
