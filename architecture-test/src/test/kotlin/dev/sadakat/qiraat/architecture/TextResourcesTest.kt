package dev.sadakat.qiraat.architecture

import org.junit.Test
import java.io.File

/**
 * The apps' text is English on every phone, so nothing in it may follow the phone's language: neither the
 * choice between "1 ayah" and "2 ayahs", nor the digits. And no text stays behind when its screen goes.
 */
class TextResourcesTest {

    private val texts: List<File> = projectRoot.walkTopDown()
        .onEnter { it == projectRoot || (it.name != "build" && !it.name.startsWith(".")) }
        .filter { it.extension == "xml" && it.parentFile.name == "values" && "/src/" in it.path }
        .toList()
        .also { found ->
            assert(found.any { it.path.isShared } && found.any { !it.path.isShared }) { "No texts found" }
        }

    /** A placeholder that is no %s, such as %d, %2$02d or %.1f. */
    private val typed = Regex("""%(?:\d+\$)?[-#+,(.0-9]*[a-rt-zA-Z]""")

    @Test
    fun `counted texts are pairs of strings, not plurals`() {
        val violations = texts.filter { "<plurals" in it.readText() }.map { "${it.path}: use countedText" }
        report(violations, "Android and Compose choose a plural by the phone's language:")
    }

    @Test
    fun `every placeholder in Android texts is %s`() {
        val violations = texts.filterNot { it.path.isShared }.flatMap { file ->
            file.readLines().filter { it.replace("%%", "").contains(typed) }.map { "${file.path}: ${it.trim()}" }
        }
        report(violations, "%d and %f write a number in the digits of the phone's language, %s as it is:")
    }

    @Test
    fun `every text of the shared screens is used`() {
        val name = Regex("""<string name="(\w+)"""")
        val imports = Regex("""(?m)^import .*$""")
        val words = projectFiles().filter { "/shared/src/" in it.path && "Test/kotlin/" !in it.path }
            .flatMapTo(HashSet()) { file -> Regex("""\w+""").findAll(file.text.replace(imports, "")).map { it.value } }
        val violations = texts.filter { it.path.isShared }.flatMap { file ->
            name.findAll(file.readText()).map {
                it.groupValues[1]
            }.filterNot(words::contains).map { "${file.name}: $it" }
        }
        report(violations, "Texts nothing shows:")
    }
}

private val String.isShared get() = "/composeResources/" in this
