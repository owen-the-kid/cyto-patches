package app.cyto.patches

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

val hdTextures = patch(CytoPatchStrings.hdTextures) {
    description(CytoPatchStrings.hdTexturesDescription)
    compatibleWith(CYTO)
    enabledByDefault(false)

    val folder = pathOption(
        "hdFolder",
        title = CytoPatchStrings.hdFolder,
        description = CytoPatchStrings.hdFolderDescription,
        required = true,
    )

    execute {
        val dir = options[folder]
        val names = dir.listContents()
        check("cyto.png" in names) { "The chosen folder has no cyto.png. Pick the hd folder." }

        files.patchNative(*HD_EDITS)

        files.list()
            .filter { it.startsWith("assets/sd/") || it.startsWith("assets/ios/sd/") }
            .forEach { files.delete(it) }

        for (name in names) {
            files.write("assets/hd/$name", dir.readFile(name) ?: error("could not read $name"))
        }
        log.info("Installed ${names.size} HD files")
    }
}

val wavAudio = patch(CytoPatchStrings.wavAudio) {
    description(CytoPatchStrings.wavAudioDescription)
    compatibleWith(CYTO)
    enabledByDefault(false)

    val folder = pathOption(
        "wavFolder",
        title = CytoPatchStrings.wavFolder,
        description = CytoPatchStrings.wavFolderDescription,
        required = true,
    )

    execute {
        val dir = options[folder]
        val names = dir.listContents().filter { it.endsWith(".wav") }
        check("Bonus1.wav" in names) { "The chosen folder has no Bonus1.wav. Pick the wav folder." }

        files.patchNative(*WAV_EDITS)

        files.list().filter { it.startsWith("assets/m4a/") }.forEach { files.delete(it) }

        // Sounds are opened through asset file descriptors, so they must be stored, not compressed.
        for (name in names) {
            files.writeStored("assets/wav/$name", dir.readFile(name) ?: error("could not read $name"))
        }
        log.info("Installed ${names.size} WAV files")
    }
}
