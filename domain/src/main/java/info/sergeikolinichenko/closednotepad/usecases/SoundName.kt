package info.sergeikolinichenko.closednotepad.usecases

// Some phones name a sound by its file, such as "Default (Diamond_&_Pearl-<uuid>.mp3)".
// This leaves only the part that means something to a person.
object SoundName {

    private val fileId = Regex("[-_ ]?[0-9a-fA-F-]*-[0-9a-fA-F]{12}(?=\\.|\\)|$)")
    private val extension = Regex("\\.(mp3|ogg|oga|wav|m4a|aac|flac|opus|mid)(?=\\)|$)", RegexOption.IGNORE_CASE)
    // What is left hanging after the id is cut off: "Diamond &"
    private val tail = Regex("[\\s&+,–-]+(?=\\)|$)")
    private val spaces = Regex("\\s+")

    fun readable(title: String): String {
        val clean = title.replace(fileId, "").replace(extension, "").replace('_', ' ')
            .replace(spaces, " ").replace(tail, "").trim()
        // A name made of nothing but an id is better shown as it is
        return if (clean.any { it.isLetterOrDigit() } && !clean.endsWith("()")) clean else title
    }
}
