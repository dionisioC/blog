void main() throws Exception {
    KeyPair pair = KeyPairGenerator.getInstance("EC").generateKeyPair();

    // Encode: any key, certificate or CRL becomes PEM text in one call.
    String publicPem = PEMEncoder.of().encodeToString(pair.getPublic());
    IO.print(publicPem);

    // Decode: ask for the type you expect and get it back, no KeyFactory dance.
    PublicKey decoded = PEMDecoder.of().decode(publicPem, PublicKey.class);
    IO.println("round trip equal? " + decoded.equals(pair.getPublic()));

    // Private keys can be written encrypted with a password.
    char[] password = "correct horse battery staple".toCharArray();
    String privatePem = PEMEncoder.of().withEncryption(password).encodeToString(pair.getPrivate());
    IO.println(privatePem.lines().findFirst().orElseThrow());
    Files.writeString(Path.of("private.pem"), privatePem);  // for the openssl check

    PrivateKey back = PEMDecoder.of().withDecryption(password).decode(privatePem, PrivateKey.class);
    IO.println("private key decrypted: " + back.getAlgorithm());
}
