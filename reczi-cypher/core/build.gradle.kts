import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.1.21"
}

group = "app.reczi.pgp"
version = "1.0"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

// Só para experiências: -Pbc=1.87 força outra versão do BouncyCastle.
providers.gradleProperty("bc").orNull?.let { v ->
    configurations.all { resolutionStrategy.eachDependency { if (requested.group == "org.bouncycastle") useVersion(v) } }
}

// Os testes da auditoria (AuditoriaTest) demoram minutos: só correm com -Pauditoria=1.
tasks.test {
    providers.gradleProperty("auditoria").orNull?.let { systemProperty("auditoria", it) }
    // Estudos de tamanho (TamanhoTest): só com -Ptamanho=1.
    providers.gradleProperty("tamanho").orNull?.let { systemProperty("tamanho", it) }
    // Amostras do poema para o detetor (AmostrasPoemaTest): só com -Pamostras=<pasta>.
    providers.gradleProperty("amostras").orNull?.let { systemProperty("amostras", it) }
    providers.gradleProperty("amostras.n").orNull?.let { systemProperty("amostras.n", it) }
    providers.gradleProperty("amostras.estilo").orNull?.let { systemProperty("amostras.estilo", it) }
}

dependencies {
    api("org.pgpainless:pgpainless-core:1.7.8")
    // BouncyCastle 1.87 por cima do 1.82 que a PGPainless 1.7.8 pede: corrige os CVEs de 2026
    // (auditoria, achado 5). A suíte toda passa com ele; GnuPgInteropTest confirma a compatibilidade.
    api("org.bouncycastle:bcpg-jdk18on:1.87")
    api("org.bouncycastle:bcprov-jdk18on:1.87")
    api("org.bouncycastle:bcutil-jdk18on:1.87")
    // Códigos QR (gerar e ler): Java puro, sem Android nem rede.
    api("com.google.zxing:core:3.5.3")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
}

// As medidas Android contra Linux (DEBIAN.md): o mesmo ficheiro corre no telemóvel (app/src/androidTest).
sourceSets.create("medir") {
    kotlin.srcDir("../tools/medir")
    compileClasspath += sourceSets.main.get().output + configurations.runtimeClasspath.get()
}

/** ./gradlew :core:medirJar   ->   core/build/libs/reczi-medir.jar   ->   java -jar reczi-medir.jar */
tasks.register<Jar>("medirJar") {
    archiveFileName = "reczi-medir.jar"
    manifest { attributes("Main-Class" to "app.reczi.pgp.medir.Medir") }
    from(sourceSets["medir"].output, sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) } })
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "META-INF/*.EC", "META-INF/versions/*/module-info.class", "module-info.class")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

/**
 * O desfazedor de disfarce para o computador, num só ficheiro com tudo o que precisa:
 *   ./gradlew :core:desfazerJar   ->   core/build/libs/reczi-desfazer.jar
 *   java -jar reczi-desfazer.jar mensagem.txt | gpg --decrypt
 */
tasks.register<Jar>("desfazerJar") {
    archiveFileName = "reczi-desfazer.jar"
    manifest { attributes("Main-Class" to "app.reczi.pgp.core.Desfazer") }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) } })
    // As assinaturas dos jars das bibliotecas deixam de valer depois de os juntar.
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "META-INF/*.EC", "META-INF/versions/*/module-info.class", "module-info.class")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
