import java.security.MessageDigest;
import java.util.HexFormat;

// Two kinds of slow: signReceipt burns CPU, lookupPrice waits on a (fake) remote call.
public class Checkout {
    public static void main(String[] args) throws Exception {
        String receipt = "";
        for (int order = 1; order <= 40; order++) {
            long price = lookupPrice("sku-" + order);
            receipt = signReceipt("order-" + order + ":" + price + ":" + receipt);
        }
        System.out.println("last signature " + receipt.substring(0, 16));
    }

    static long lookupPrice(String sku) throws InterruptedException {
        Thread.sleep(25); // waiting, not computing
        return 1000 + sku.length();
    }

    static String signReceipt(String text) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] digest = text.getBytes();
        for (int i = 0; i < 20_000; i++) {
            digest = sha.digest(digest);
        }
        return HexFormat.of().formatHex(digest);
    }
}
