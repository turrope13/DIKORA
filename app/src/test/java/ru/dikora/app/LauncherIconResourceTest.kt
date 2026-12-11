package ru.dikora.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LauncherIconResourceTest {
    @Test fun launcherIconUsesAdaptiveLayersAndMonochrome() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = context.resources.getXml(R.drawable.ic_dikora)
        try {
            val tags = mutableListOf<String>()
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG) tags.add(parser.name)
                parser.next()
            }
            assertEquals(listOf("adaptive-icon", "background", "foreground", "monochrome"), tags)
        } finally {
            parser.close()
        }
    }

    @Test fun manifestPointsToAdaptiveLauncherResource() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(R.drawable.ic_dikora, context.applicationInfo.icon)
    }
}
