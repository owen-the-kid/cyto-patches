package app.cyto.patches

import app.reseam.patch.patch

private const val LEVELS_PLIST = "assets/Levels.plist"
private const val STORY_PLIST = "assets/story.plist"
private const val STORY_IPHONE_PLIST = "assets/story-iphone.plist"
private const val LEVEL_FILE = """level_4_\d+\.plist"""

val world4 = patch(CytoPatchStrings.world4) {
    description(CytoPatchStrings.world4Description)
    compatibleWith(CYTO)
    enabledByDefault(false)

    val folder = pathOption(
        "levelsFolder",
        title = CytoPatchStrings.levelsFolder,
        description = CytoPatchStrings.levelsFolderDescription,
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
        val names = dir.listContents().filter { Regex(LEVEL_FILE).matches(it) }
        check(names.isNotEmpty()) { "The chosen folder has no level_4_*.plist files." }
        for (name in names) {
            files.write("assets/Levels/iPad/4/$name", dir.readFile(name) ?: error("could not read $name"))
        }

        // The pack menu is built from Levels.plist; a world missing there is shown as "Coming Soon".
        val levels = (files.read(LEVELS_PLIST) ?: error("$LEVELS_PLIST not found")).toString(Charsets.UTF_8)
        files.write(LEVELS_PLIST, addWorld4(levels, options[unlock]).toByteArray(Charsets.UTF_8))
        log.info("Added World 4 with ${names.size} level files")
    }
}

val storyMemories = patch(CytoPatchStrings.storyMemories) {
    description(CytoPatchStrings.storyMemoriesDescription)
    compatibleWith(CYTO)

    execute {
        val story = (files.read(STORY_PLIST) ?: error("$STORY_PLIST not found")).toString(Charsets.UTF_8)
        val phone = (files.read(STORY_IPHONE_PLIST) ?: error("$STORY_IPHONE_PLIST not found")).toString(Charsets.UTF_8)
        files.write(STORY_PLIST, withStoryMemories(story, phone).toByteArray(Charsets.UTF_8))

        files.patchNative(*STORY_EDITS)
        log.info("Story slots 4 and 5 now unlock at 240 and 340 memories")
    }
}

// 128 bytes of ARM: cmp r1,#N / moveq r0,#value / bxeq lr for N=1..4 and 0, then mvn r0,#0x80000000 / bx lr, padded with nops.
val UNLOCK_THRESHOLDS =
    "010051e3" + "5000a003" + "1eff2f01" +
        "020051e3" + "8c00a003" + "1eff2f01" +
        "030051e3" + "f000a003" + "1eff2f01" +
        "040051e3" + "550fa003" + "1eff2f01" +
        "000051e3" + "0f00a003" + "1eff2f01" +
        "0201e0e3" + "1eff2fe1" +
        "0000a0e1".repeat(15)

// CTStatsHelper::bonusesForUnlockStory(int): 0 -> 15, 1 -> 80, 2 -> 140, 3 -> 240, 4 -> 340, else never.
// Replaces the original function (first word 18482de9) with a compare-and-return chain.
val STORY_EDITS get() = arrayOf(NativeEdit(0x23800c, hex("18482de9"), hex(UNLOCK_THRESHOLDS)))

// Two compile-time bools in .rodata that add cards after the worlds: newWorld (1 -> 0) and joinFacebook (1 -> 0).
val HIDE_EDITS = arrayOf(
    NativeEdit(0x5363d4, hex("01"), hex("00")),
    NativeEdit(0x5363d7, hex("01"), hex("00")),
)

val hideCards = patch(CytoPatchStrings.hideCards) {
    description(CytoPatchStrings.hideCardsDescription)
    compatibleWith(CYTO)

    execute {
        files.patchNative(*HIDE_EDITS)
    }
}
