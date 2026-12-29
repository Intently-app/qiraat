package dev.sadakat.qiraat.core.domain.stories

import dev.sadakat.qiraat.core.domain.reels.ReelPassage

/**
 * What is shown while a scene's ayahs are recited: places, things and light. Never a prophet, nor any person.
 * [touches] is how many touches it answers, each taking it a step further.
 */
enum class ScenePicture(val touches: Int = 0) {
    SHORE,
    SHIP,
    STORM,
    DEEP,

    /** The night, then the sea, then the fish, then a light. */
    DARK(touches = 3),
    RISE,

    /** A gourd vine, growing. */
    VINE(touches = 3),

    /** A town, its windows lighting up. */
    TOWN(touches = 4),
}

/** One scene of a story: [passage] is recited while [picture] is shown. */
data class StoryScene(val passage: ReelPassage, val picture: ScenePicture)

/**
 * A prophet's story, told by the ayahs alone: nothing is retold or added. Which ayahs, in which order, and what
 * each picture shows is for a person with the knowledge to approve before a story is in a release (issues 85
 * and 195).
 */
enum class Story(val scenes: List<StoryScene>) {
    YUNUS(
        listOf(
            scene(37, 139..139, ScenePicture.SHORE),
            scene(37, 140..140, ScenePicture.SHIP),
            scene(37, 141..141, ScenePicture.STORM),
            scene(37, 142..142, ScenePicture.DEEP),
            scene(21, 87..87, ScenePicture.DARK),
            scene(21, 88..88, ScenePicture.RISE),
            scene(37, 145..146, ScenePicture.VINE),
            scene(37, 147..148, ScenePicture.TOWN),
        ),
    ),
}

private fun scene(surah: Int, ayahs: IntRange, picture: ScenePicture) =
    StoryScene(ReelPassage(surah, ayahs.first, ayahs.last), picture)
