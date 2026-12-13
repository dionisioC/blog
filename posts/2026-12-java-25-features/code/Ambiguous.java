import module java.base;     // exports java.util, which has List
import module java.desktop;  // exports java.awt, which also has List
import java.util.List;       // delete this line to see the error

public class Ambiguous {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>();
        System.out.println(names);
    }
}
