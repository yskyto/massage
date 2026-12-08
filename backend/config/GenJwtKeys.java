import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

public class GenJwtKeys {
    public static void main(String[] args) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair kp = gen.generateKeyPair();
        String priv = Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded());
        String pub = Base64.getEncoder().encodeToString(kp.getPublic().getEncoded());
        Files.writeString(Paths.get(args[0]), priv);
        Files.writeString(Paths.get(args[1]), pub);
        System.out.println("PRIVATE_B64_LEN=" + priv.length());
        System.out.println("PUBLIC_B64_LEN=" + pub.length());
    }
}
