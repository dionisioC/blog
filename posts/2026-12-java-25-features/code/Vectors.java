import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorSpecies;

public class Vectors {
    static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_PREFERRED;

    // c[i] = a[i] * a[i] + b[i] * b[i], several lanes per CPU instruction
    static void sumOfSquares(float[] a, float[] b, float[] c) {
        int i = 0;
        for (; i < SPECIES.loopBound(a.length); i += SPECIES.length()) {
            var va = FloatVector.fromArray(SPECIES, a, i);
            var vb = FloatVector.fromArray(SPECIES, b, i);
            va.mul(va).add(vb.mul(vb)).intoArray(c, i);
        }
        for (; i < a.length; i++) { // the tail that doesn't fill a whole vector
            c[i] = a[i] * a[i] + b[i] * b[i];
        }
    }

    public static void main(String[] args) {
        float[] a = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
        float[] b = {10, 9, 8, 7, 6, 5, 4, 3, 2, 1};
        float[] c = new float[a.length];
        sumOfSquares(a, b, c);
        System.out.println(SPECIES);
        System.out.println(java.util.Arrays.toString(c));
    }
}
