package app.cyto.patches

import app.reseam.patch.FileScope
import app.reseam.patch.OptionPath
import app.reseam.patch.patch

// Offsets are in the original armeabi-v7a libCyto.so. The resource search order is hard-coded there as
// ["sd", "ios/sd"] with content scale 1.0, and the sound folder/extension is one shared "m4a" string.
private const val OFF_AUDIO_FOLDER = 0x52d0ae
private const val OFF_SD = 0x52d0b2
private const val OFF_IOS_SD = 0x52d0b5
private const val OFF_CONTENT_SCALE = 0x19d8f4

// sd -> hd, ios/sd -> ios/hd, and content scale factor 1.0 -> 2.0 (mov r1,#0x3f800000 -> mov r1,#0x40000000)
val HD_EDITS = arrayOf(
    NativeEdit(OFF_SD, cstr("sd"), cstr("hd")),
    NativeEdit(OFF_IOS_SD, cstr("ios/sd"), cstr("ios/hd")),
    NativeEdit(OFF_CONTENT_SCALE, hex("fe15a0e3"), hex("0111a0e3")),
)

// "m4a" is both the sound search folder and the file extension: m4a -> wav
val WAV_EDITS = arrayOf(NativeEdit(OFF_AUDIO_FOLDER, cstr("m4a"), cstr("wav")))

private const val LEVELS_PLIST = "assets/Levels.plist"
private val LEVEL_PATH = Regex("""Levels/iPad/4/level_4_\d+\.plist""")

// Files Windows and macOS drop into folders; they are not game assets.
private val JUNK_FILES = setOf("thumbs.db", "desktop.ini", ".ds_store")

class UpgradeResult(val hd: Int, val wav: Int, val levels: Int)

/**
 * Installs the "full upgrade" archive made by the desktop helper from the game's own folders:
 * hd/ (2x textures), wav/ (sound files) and Levels/iPad/4/ (World 4). Any of the three may be left out of
 * the archive; each part that is present is applied.
 */
fun installUpgrade(files: FileScope, archive: ByteArray, unlockFragments: Long): UpgradeResult {
    var hd = 0
    var wav = 0
    var levels = 0
    var sawCytoPng = false
    var sawBonusWav = false

    forEachTarEntry(archive) { rawPath, data ->
        val path = cleanArchivePath(rawPath) ?: return@forEachTarEntry
        if (path.substringAfterLast('/').lowercase() in JUNK_FILES) return@forEachTarEntry
        when {
            path.startsWith("hd/") -> {
                files.write("assets/$path", data)
                hd++
                if (path == "hd/cyto.png") sawCytoPng = true
            }
            path.startsWith("wav/") && path.count { it == '/' } == 1 && path.endsWith(".wav", ignoreCase = true) -> {
                // Sounds are opened through asset file descriptors, so they must be stored, not compressed.
                files.writeStored("assets/$path", data)
                wav++
                if (path == "wav/Bonus1.wav") sawBonusWav = true
            }
            LEVEL_PATH.matches(path) -> {
                files.write("assets/$path", data)
                levels++
            }
        }
    }

    check(hd + wav + levels > 0) { "The archive has none of hd/, wav/ or Levels/iPad/4/. Make it again with the helper." }

    if (hd > 0) {
        check(sawCytoPng) { "The hd folder in the archive has no cyto.png, so it is not the game's hd folder." }
        files.patchNative(*HD_EDITS)
        files.list().filter { it.startsWith("assets/sd/") || it.startsWith("assets/ios/sd/") }.forEach { files.delete(it) }
    }
    if (wav > 0) {
        check(sawBonusWav) { "The wav folder in the archive has no Bonus1.wav, so it is not the game's wav folder." }
        files.patchNative(*WAV_EDITS)
        files.list().filter { it.startsWith("assets/m4a/") }.forEach { files.delete(it) }
    }
    if (levels > 0) {
        // The pack menu is built from Levels.plist; a world missing there is shown as "Coming Soon".
        val plist = (files.read(LEVELS_PLIST) ?: error("$LEVELS_PLIST not found")).toString(Charsets.UTF_8)
        files.write(LEVELS_PLIST, addWorld4(plist, unlockFragments).toByteArray(Charsets.UTF_8))
    }
    return UpgradeResult(hd, wav, levels)
}

private const val ARCHIVE_NAME = "cyto-upgrade.tar.gz"

class UpgradeArchive(val name: String, val bytes: ByteArray)

private fun isArchive(name: String) = name.endsWith(".tar.gz", ignoreCase = true) || name.endsWith(".tgz", ignoreCase = true)

/**
 * Finds and reads the archive the helper made. Reseam's folder options cannot take a single file, so pointing the
 * option at the archive itself fails inside the engine; say what to do instead. Copying a folder with adb or a
 * file manager often nests it one level deeper (cyto-upgrade/cyto-upgrade/cyto-upgrade.tar.gz), so look there too,
 * and when nothing is found say what the folder does contain.
 */
fun readUpgradeArchive(dir: OptionPath): UpgradeArchive {
    // Try the expected filename directly before relying on directory listing.
    // This also works around hosts where listContents() returns an empty list.
    val directBytes = try {
        dir.readFile(ARCHIVE_NAME)
    } catch (e: Exception) {
        null
    }

    if (directBytes != null) {
        return UpgradeArchive(ARCHIVE_NAME, directBytes)
    }

    val names = try {
        dir.listContents()
    } catch (e: Exception) {
        throw IllegalStateException(
            "Cannot list the Upgrade folder. Choose the folder " +
                "containing $ARCHIVE_NAME.",
            e,
        )
    }

    val direct = names.filter(::isArchive)
    check(direct.size <= 1) {
        "Expected one archive in the Upgrade folder but found " +
            "${direct.size}: ${direct.joinToString()}."
    }

    if (direct.size == 1) {
        val name = direct.single()
        return UpgradeArchive(
            name,
            dir.readFile(name) ?: error("Could not read $name"),
        )
    }

    // Also support one-level nested folders.
    for (name in names) {
        val bytes = try {
            dir.readFile("$name/$ARCHIVE_NAME")
        } catch (e: Exception) {
            null
        }

        if (bytes != null) {
            return UpgradeArchive("$name/$ARCHIVE_NAME", bytes)
        }
    }

    val contents = if (names.isEmpty()) {
        "nothing"
    } else {
        names.take(12).joinToString()
    }

    error(
        "No $ARCHIVE_NAME in the Upgrade folder. " +
            "The folder contains: $contents. " +
            "Put $ARCHIVE_NAME directly inside the folder you choose."
    )
}

val fullUpgrade = patch(CytoPatchStrings.fullUpgrade) {
    description(CytoPatchStrings.fullUpgradeDescription)
    compatibleWith(CYTO)
    enabledByDefault(false)

    val folder = pathOption(
        "upgradeFolder",
        title = CytoPatchStrings.upgradeFolder,
        description = CytoPatchStrings.upgradeFolderDescription,
        required = true,
    )
    val unlock = intOption(
        "unlockFragments",
        title = CytoPatchStrings.unlockFragments,
        description = CytoPatchStrings.unlockFragmentsDescription,
        default = 140,
    )

    execute {
        val dir = options[folder]
        val archive = readUpgradeArchive(dir).also { log.info("Using ${it.name}") }.bytes
        val result = installUpgrade(files, archive, options[unlock])
        log.info("Full upgrade: ${result.hd} HD files, ${result.wav} WAV files, ${result.levels} World 4 levels")
    }
}
