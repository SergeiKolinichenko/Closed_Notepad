package info.sergeikolinichenko.closednotepad.usecases

import info.sergeikolinichenko.closednotepad.usecases.InlineMarkdown.Span
import org.junit.Assert.assertEquals
import org.junit.Test

class InlineMarkdownTest {

    @Test
    fun boldItalicCodeAndStrike() {
        assertEquals(
            listOf(
                Span("Press "), Span("ESC", bold = true), Span(" on the "), Span("main", italic = true),
                Span(" screen, run "), Span("ls -a", code = true), Span(" "), Span("old", strike = true)
            ),
            InlineMarkdown.parse("Press **ESC** on the *main* screen, run `ls -a` ~~old~~")
        )
    }

    @Test
    fun webLinksKeepTheirAddressFileLinksBecomeText() {
        assertEquals(
            listOf(Span("Guide", link = "https://example.com/a"), Span(" · Manual, part 2")),
            InlineMarkdown.parse("[Guide](https://example.com/a) · [Manual, part 2](<Docs/Costa 03 — manual.doc>)")
        )
    }

    @Test
    fun plainTextIsLeftAlone() {
        assertEquals("file_name_here 2 * 3 = 6 and a_b", InlineMarkdown.strip("file_name_here 2 * 3 = 6 and a_b"))
        assertEquals("**not closed", InlineMarkdown.strip("**not closed"))
        assertEquals("a*b*", InlineMarkdown.strip("a\\*b\\*"))
    }
}
