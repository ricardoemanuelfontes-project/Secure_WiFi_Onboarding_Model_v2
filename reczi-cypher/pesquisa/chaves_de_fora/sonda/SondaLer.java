// Sonda da segunda releitura (23-12-2026): chama o código compilado do núcleo que estiver em
// core/build/classes. Antes da correção (6c29453), as formas davam ESCAPA e o tempo quadruplicava
// ao duplicar o texto; depois, devem dar "avisa" e crescer em linha reta.
// Uso, a partir de reczi-cypher/core, depois de "gradle --offline classes":
//   java -cp "build/classes/kotlin/main:<kotlin-stdlib-2.1.21.jar>:<bcprov, bcpg e bcutil 1.87>:<pgpainless-core-1.7.8.jar>" \
//       ../pesquisa/chaves_de_fora/sonda/SondaLer.java
// (os .jar estão na cache do Gradle, em ~/.gradle/caches/modules-2/files-2.1/).
public class SondaLer {
    public static void main(String[] a) {
        for (int k : new int[]{5_000, 10_000, 20_000}) {
            String s = "a" + "\u0301\u0316".repeat(k);
            long t0 = System.nanoTime();
            Object r = app.reczi.pgp.core.Disguise.INSTANCE.reveal(s);
            long t1 = System.nanoTime();
            System.out.printf("Disguise.reveal, %6d pares de marcas: %6d ms (resultado: %s)%n", k, (t1 - t0) / 1_000_000, r);
        }
    }
}
