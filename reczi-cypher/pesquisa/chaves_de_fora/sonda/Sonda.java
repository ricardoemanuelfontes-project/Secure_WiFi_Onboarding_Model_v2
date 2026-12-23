// Sonda da segunda releitura (23-12-2026): chama o código compilado do núcleo que estiver em
// core/build/classes. Antes da correção (6c29453), as formas davam ESCAPA e o tempo quadruplicava
// ao duplicar o texto; depois, devem dar "avisa" e crescer em linha reta.
// Uso, a partir de reczi-cypher/core, depois de "gradle --offline classes":
//   java -cp "build/classes/kotlin/main:<kotlin-stdlib-2.1.21.jar>:<bcprov, bcpg e bcutil 1.87>:<pgpainless-core-1.7.8.jar>" \
//       ../pesquisa/chaves_de_fora/sonda/Sonda.java
// (os .jar estão na cache do Gradle, em ~/.gradle/caches/modules-2/files-2.1/).
import java.text.Normalizer;
import java.util.*;

public class Sonda {
    static Set<String> emails(String uid) {
        return app.reczi.pgp.core.ChavesDeFora.INSTANCE.emailsDe(uid);
    }
    static String cp(int c) { return new String(Character.toChars(c)); }

    public static void main(String[] a) {
        String[][] casos = {
            {"CGJ U+034F dentro", "CERT.PT <ce\u034Frt@cert.pt>"},
            {"seletor de variante U+FE0F no fim", "CERT.PT <cert@cert.pt\uFE0F>"},
            {"preenchimento hangul U+3164 no fim", "CERT.PT <cert@cert.pt\u3164>"},
            {"preenchimento hangul U+3164 no princípio", "CERT.PT <\u3164cert@cert.pt>"},
            {"preenchimento hangul U+FFA0 no fim", "CERT.PT <cert@cert.pt\uFFA0>"},
            {"preenchimento hangul U+115F antes do @", "CERT.PT <cert\u115F@cert.pt>"},
            {"seletor mongol U+180B no fim", "CERT.PT <cert@cert.pt\u180B>"},
            {"vogal khmer U+17B4 no fim", "CERT.PT <cert@cert.pt\u17B4>"},
            {"seletor de variante U+E0100 no fim", "CERT.PT <cert@cert.pt" + cp(0xE0100) + ">"},
            {"ignorável por atribuir U+E0002 no fim", "CERT.PT <cert@cert.pt" + cp(0xE0002) + ">"},
            {"ignorável por atribuir U+2065 antes do @", "CERT.PT <cert\u2065@cert.pt>"},
            {"controlo U+0001 antes do @", "CERT.PT <cert\u0001@cert.pt>"},
            {"emoji colado no fim", "CERT.PT cert@cert.pt" + cp(0x1F600)},
            {"símbolo do BMP colado no fim (controlo)", "CERT.PT cert@cert.pt\u2713"},
            {"barra vertical antes", "CERT.PT|cert@cert.pt"},
            {"barra antes", "CERT.PT/cert@cert.pt"},
            {"igual antes", "CERT.PT=cert@cert.pt"},
            {"ponto antes (limite esperado)", "CERT.PT.cert@cert.pt"},
            {"300 letras e | antes", "a".repeat(300) + "|cert@cert.pt"},
        };
        for (String[] c : casos) {
            Set<String> e = emails(c[1]);
            System.out.printf("%-45s %s  %s%n", c[0], e.contains("cert@cert.pt") ? "avisa  " : "ESCAPA ", e);
        }
        System.out.println();
        for (int k : new int[]{5_000, 10_000, 20_000, 40_000}) {
            String s = "a" + "\u0301\u0316".repeat(k);
            long t0 = System.nanoTime();
            Normalizer.normalize(s, Normalizer.Form.NFKC);
            long t1 = System.nanoTime();
            emails(s);
            long t2 = System.nanoTime();
            String f = "a" + ("\uFF9E\u0301").repeat(k);
            long t3 = System.nanoTime();
            Normalizer.normalize(f, Normalizer.Form.NFKC);
            long t4 = System.nanoTime();
            System.out.printf("marcas alternadas, %6d pares: NFKC %6d ms, emailsDe %6d ms; U+FF9E com U+0301: NFKC %6d ms%n",
                k, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000, (t4 - t3) / 1_000_000);
        }
    }
}
