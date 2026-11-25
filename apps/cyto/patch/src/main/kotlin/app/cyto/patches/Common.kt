package app.cyto.patches

import app.reseam.patch.FileScope

const val CYTO = "com.room8.Cyto"
const val TARGET_SDK = 34

private const val LIB = "lib/armeabi-v7a/libCyto.so"

fun hex(text: String): ByteArray = ByteArray(text.length / 2) { text.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

/** A NUL-terminated ASCII string, as stored in the library. */
fun cstr(text: String): ByteArray = (text + "\u0000").toByteArray(Charsets.US_ASCII)

/**
 * One in-place edit of libCyto.so. [expect] is checked against the file first (it may be shorter than
 * [replace]), so a different build of the library fails the patch instead of being corrupted.
 */
class NativeEdit(val offset: Int, val expect: ByteArray, val replace: ByteArray) {
    init {
        require(expect.size <= replace.size) { "expected bytes longer than replacement at 0x${offset.toString(16)}" }
    }
}

fun FileScope.patchNative(vararg edits: NativeEdit) {
    val data = read(LIB) ?: error("$LIB not found in this APK")
    for (edit in edits) {
        val at = "0x" + edit.offset.toString(16)
        check(edit.offset + edit.replace.size <= data.size) { "offset $at is outside $LIB" }
        for (i in edit.expect.indices) {
            check(data[edit.offset + i] == edit.expect[i]) {
                "Unexpected bytes at $at in $LIB. This patch is for the original Cyto 1.0 library."
            }
        }
        edit.replace.copyInto(data, edit.offset)
    }
    write(LIB, data)
}

private val DICT_TAG = Regex("<dict>|</dict>")

/** The `<dict>...</dict>` that directly contains the character at [markerIndex]. */
fun enclosingDict(text: String, markerIndex: Int): IntRange {
    val open = ArrayDeque<Int>()
    for (m in DICT_TAG.findAll(text.substring(0, markerIndex))) {
        if (m.value == "<dict>") open.addLast(m.range.first) else open.removeLast()
    }
    val start = open.lastOrNull() ?: error("no enclosing <dict> found")
    var depth = 0
    for (m in DICT_TAG.findAll(text.substring(start))) {
        depth += if (m.value == "<dict>") 1 else -1
        if (depth == 0) return start until (start + m.range.last + 1)
    }
    error("unterminated <dict>")
}

private val POSITION = Regex("<key>Position</key>\\s*<string>[^<]*</string>")
private val SCALE = Regex("<key>ScaleTo</key>\\s*<(?:integer|real)>[^<]*</(?:integer|real)>\\s*")
private const val PLACEHOLDER = "<string>story_cloud_shadow.png</string>"

/** Adds a fourth pack (level_4_1..27) to Levels.plist text. Returns the text unchanged if it already has one. */
fun addWorld4(levelsPlist: String, unlockFragments: Long): String {
    if (levelsPlist.contains("<string>level_4_1</string>")) return levelsPlist
    val pack = StringBuilder("\t\t<dict>\n\t\t\t<key>Levels</key>\n\t\t\t<array>\n")
    for (i in 1..27) {
        pack.append("\t\t\t\t<dict>\n\t\t\t\t\t<key>PlistName</key>\n\t\t\t\t\t<string>level_4_$i</string>\n\t\t\t\t</dict>\n")
    }
    pack.append("\t\t\t</array>\n\t\t\t<key>UnlockPack</key>\n\t\t\t<integer>$unlockFragments</integer>\n\t\t</dict>\n")
    val at = levelsPlist.lastIndexOf("\t</array>")
    check(at >= 0) { "unexpected Levels.plist layout" }
    return levelsPlist.substring(0, at) + pack + levelsPlist.substring(at)
}

/**
 * The iPad story.plist has two placeholder clouds where the last two memories belong. The complete original
 * entries live in story-iphone.plist: copy them across, keeping the iPad positions.
 */
fun withStoryMemories(story: String, iphoneStory: String): String {
    var result = story
    for (frame in listOf("story_frame_4.png", "story_frame_5.png")) {
        val marker = result.indexOf(PLACEHOLDER)
        check(marker >= 0) { "Both story placeholders are already replaced." }
        val old = enclosingDict(result, marker)
        val position = POSITION.find(result.substring(old))?.value ?: error("placeholder has no Position")

        val source = iphoneStory.indexOf("<string>$frame</string>")
        check(source >= 0) { "$frame not found in story-iphone.plist" }
        var item = iphoneStory.substring(enclosingDict(iphoneStory, source))
        item = SCALE.replace(item, "")
        item = POSITION.replace(item) { position }
        item = item.replaceFirst(position, "$position\n\t\t\t\t\t<key>ScaleTo</key>\n\t\t\t\t\t<real>0.88</real>")
        result = result.substring(0, old.first) + item + result.substring(old.last + 1)
    }
    return result
}
