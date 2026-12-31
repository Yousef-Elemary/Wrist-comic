package com.yousef.wristcomic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StageParserTest {
    @Test fun readsDurationOnSameLine() = assertEquals(
        Stages(90, 240, 80, 10),
        StageParser.parse(listOf("Deep 1h 30m", "Light 4h", "REM 1h 20min", "Awake 10 min")))

    @Test fun readsDurationOnFollowingLine() = assertEquals(
        Stages(90, 240, 80, 0),
        StageParser.parse(listOf("Deep", "1:30", "Light", "4:00", "REM", "1:20")))

    @Test fun needsDeepLightAndRem() = assertNull(StageParser.parse(listOf("Deep 1h", "Light 4h")))

    @Test fun ignoresAverageLines() = assertNull(
        StageParser.parse(listOf("Average deep 1h", "Light 4h", "REM 1h")))

    @Test fun rejectsImpossiblyShortNights() = assertNull(
        StageParser.parse(listOf("Deep 10m", "Light 20m", "REM 5m")))
}
