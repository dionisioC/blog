import javax.crypto.KDF;
import javax.crypto.SecretKey;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.SecretKeySpec;

// Inputs and expected output are Test Case 1 of RFC 5869, Appendix A.1.
void main() throws Exception {
    HexFormat hex = HexFormat.of();
    byte[] ikm = hex.parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b");
    byte[] salt = hex.parseHex("000102030405060708090a0b0c");
    byte[] info = hex.parseHex("f0f1f2f3f4f5f6f7f8f9");

    KDF hkdf = KDF.getInstance("HKDF-SHA256");
    var params = HKDFParameterSpec.ofExtract()
            .addIKM(new SecretKeySpec(ikm, "Generic"))
            .addSalt(salt)
            .thenExpand(info, 42);

    byte[] okm = hkdf.deriveData(params);
    IO.println("OKM = " + hex.formatHex(okm));

    // The usual job: turn a shared secret into a key for a cipher.
    SecretKey aesKey = hkdf.deriveKey("AES", HKDFParameterSpec.ofExtract()
            .addIKM(new SecretKeySpec(ikm, "Generic"))
            .addSalt(salt)
            .thenExpand("orders-v1".getBytes(), 32));
    IO.println(aesKey.getAlgorithm() + " key, " + aesKey.getEncoded().length * 8 + " bits");
}
