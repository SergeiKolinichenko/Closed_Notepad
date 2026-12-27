package info.sergeikolinichenko.closednotepad.usecases

import org.junit.Assert.assertEquals
import org.junit.Test

class SoundNameTest {

    @Test
    fun fileName_losesIdExtensionAndUnderscores() {
        assertEquals(
            "По умолчанию (Diamond & Pearl)",
            SoundName.readable("По умолчанию (Diamond_&_Pearl-1b2c3d4e-aaaa-bbbb-cccc-ad09e5ed1ed2.mp3)")
        )
        assertEquals(
            "По умолчанию (Diamond)",
            SoundName.readable("По умолчанию (Diamond_&_1b2c3d4e-aaaa-bbbb-cccc-ad09e5ed1ed2.mp3)")
        )
        assertEquals("My bell", SoundName.readable("My_bell.ogg"))
    }

    @Test
    fun ordinaryName_staysAsItIs() {
        assertEquals("Diamond", SoundName.readable("Diamond"))
        assertEquals("Default (Pixie Dust)", SoundName.readable("Default (Pixie Dust)"))
        assertEquals("Ding-dong 2.0", SoundName.readable("Ding-dong 2.0"))
    }

    @Test
    fun onlyAnId_isNotEmptied() {
        val id = "1b2c3d4e-aaaa-bbbb-cccc-ad09e5ed1ed2.mp3"
        assertEquals(id, SoundName.readable(id))
    }
}
