package ru.dikora.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.ai.AiModelManager
import ru.dikora.app.data.ai.AiModelRegistry
import ru.dikora.app.data.map.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreOfflineResourceBarrierTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun offlineCatalogRejectsMutationsWithoutChangingSnapshot() = runBlocking {
        val catalog = OfflineMapCatalog(context)
        val before = catalog.snapshot()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(catalog.import(Uri.parse("content://test/map")) is OfflineMapImportResult.Rejected)
            assertTrue(catalog.verify("missing") is OfflineMapVerificationResult.Failed)
            assertTrue(catalog.activate("missing").isFailure)
            assertTrue(catalog.deactivate().isFailure)
            assertTrue(catalog.remove("missing").isFailure)
            assertEquals(before, catalog.snapshot())
        }
    }

    @Test fun modelCleanupAndDeletionDoNotChangeFilesDuringExclusiveLease() {
        val manager = AiModelManager(context)
        val model = AiModelRegistry.ALL_MODELS.first()
        val file = manager.getModelFile(model)
        val part = File(file.parentFile, "${file.name}.part")
        // The real installed model must not be modified by this test.
        val sentinel = File(file.parentFile, "restore-test-${java.util.UUID.randomUUID()}.part")
        try {
            sentinel.writeText("test")
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                assertFalse(manager.deleteModel(model))
                manager.cleanupLeftoverPartFiles()
                assertEquals("test", sentinel.readText())
            }
        } finally {
            sentinel.delete()
        }
    }
}
