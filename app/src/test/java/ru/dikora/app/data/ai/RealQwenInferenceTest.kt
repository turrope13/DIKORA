package ru.dikora.app.data.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Dedicated Real Qwen GGUF Inference Test (P0 requirement for Stage 84).
 *
 * Strict separation from mock or deterministic fallback tests:
 * 1. Checks for real GGUF weights:
 *    - Model: Qwen/Qwen2.5-0.5B-Instruct-GGUF
 *    - File: qwen2.5-0.5b-instruct-q4_k_m.gguf
 *    - Expected size: 491,400,032 bytes
 *    - Expected SHA-256: 74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db
 * 2. If weights are not present OR native llama.cpp runtime is unavailable in current JVM,
 *    the test is explicitly marked as BLOCKED (via JUnit Assume), NEVER passing falsely as a mock.
 * 3. When weights and runtime are present, executes real inference with prompt:
 *    «Объясни по-русски, чем отличается спиннинг от поплавочной удочки. Назови три отличия».
 * 4. Validates real token generation, non-empty response, Russian vocabulary, repeated calls and cleanup.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealQwenInferenceTest {

    private lateinit var context: Context
    private lateinit var modelManager: AiModelManager

    companion object {
        const val EXPECTED_MODEL_FILENAME = "qwen2.5-0.5b-instruct-q4_k_m.gguf"
        const val EXPECTED_SIZE_BYTES = 491_400_032L
        const val EXPECTED_SHA256 = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
        const val TEST_PROMPT = "Объясни по-русски, чем отличается спиннинг от поплавочной удочки. Назови три отличия."
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        modelManager = AiModelManager(context)
    }

    private fun findCandidateModelFile(): File? {
        val candidates = listOfNotNull(
            System.getProperty("dikora.gguf.path")?.let { File(it) },
            System.getenv("DIKORA_GGUF_PATH")?.let { File(it) },
            File(context.filesDir, "ai_models/$EXPECTED_MODEL_FILENAME"),
            File(context.filesDir, "ai_models/${AiModelRegistry.QWEN_2_5_0_5B.id}.gguf"),
            File("/tmp/$EXPECTED_MODEL_FILENAME"),
            File("models/$EXPECTED_MODEL_FILENAME")
        )
        return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 0 }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(65536)
            var read: Int
            while (fis.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Test
    fun testRealQwenInferenceExecutionOrBlocked() {
        val modelFile = findCandidateModelFile()

        // 1. If real GGUF model file is absent, mark as BLOCKED (not PASSED)
        if (modelFile == null || !modelFile.exists()) {
            val blockMsg = "BLOCKED: Real GGUF model file '$EXPECTED_MODEL_FILENAME' ($EXPECTED_SIZE_BYTES bytes) " +
                "is not present in this test environment. In accordance with user constraints, the 491MB model " +
                "is not bundled in git repository or base APK. Model must be downloaded via AiModelDownloadManager or provided via DIKORA_GGUF_PATH."
            System.err.println(blockMsg)
            assumeTrue(blockMsg, false)
            return
        }

        // 2. Validate exact file size
        val actualSize = modelFile.length()
        assertEquals(
            "GGUF model file size must match official Qwen2.5-0.5B-Instruct Q4_K_M release exactly",
            EXPECTED_SIZE_BYTES,
            actualSize
        )

        // 3. Validate GGUF Magic Header ('G', 'G', 'U', 'F')
        assertTrue("File must have valid GGUF magic header", modelManager.verifyGgufHeader(modelFile))

        // 4. Validate SHA-256 Checksum
        val actualSha256 = computeSha256(modelFile)
        assertEquals(
            "GGUF model SHA-256 checksum mismatch (corrupted download or wrong file)",
            EXPECTED_SHA256.lowercase(),
            actualSha256.lowercase()
        )

        // 5. Verify Native llama.cpp JNI Runtime Availability
        if (!LlamaCppRuntime.isRuntimeAvailable()) {
            val blockMsg = "BLOCKED: Native llama.cpp JNI runtime (libdikora_llama_jni.so) is not loaded in current JVM. " +
                "Native library is compiled for target Android ABI (arm64-v8a) and requires Android execution environment: ${LlamaCppRuntime.loadError}"
            System.err.println(blockMsg)
            assumeTrue(blockMsg, false)
            return
        }

        // 6. Execute REAL QWEN INFERENCE (Step-by-step)
        println("=== Starting Real Qwen2.5-0.5B Inference Test ===")
        val nCtx = 1024
        val nThreads = 4

        // 6.1 Native Model Load
        val modelPtr = LlamaCppRuntime.nativeLoadModel(modelFile.absolutePath, nThreads, nCtx)
        assertTrue("nativeLoadModel must return a valid non-zero handle", modelPtr > 0L)

        // 6.2 Native Context Creation
        val ctxPtr = LlamaCppRuntime.nativeCreateContext(modelPtr, nCtx, nThreads)
        assertTrue("nativeCreateContext must return a valid non-zero handle", ctxPtr > 0L)

        try {
            // 6.3 ChatML Tokenization
            val systemPrompt = "Ты — русскоязычный бортовой ассистент DIKORA. Эксперт по снаряжению, рыбалке и охоте."
            val fullPrompt = QwenTokenizer.buildChatPrompt(systemPrompt, TEST_PROMPT, "")
            val promptTokens = LlamaCppRuntime.nativeTokenize(modelPtr, fullPrompt.encodeToByteArray())
            assertTrue("Prompt tokens must not be empty", promptTokens.isNotEmpty())
            assertTrue("Prompt tokens count (${promptTokens.size}) within context budget", promptTokens.size < nCtx - 64)

            // 6.4 Context Evaluation (Eval)
            val evalOk = LlamaCppRuntime.nativeEval(ctxPtr, promptTokens, promptTokens.size)
            assertTrue("nativeEval of prompt tokens must succeed", evalOk)

            // 6.5 Token-by-Token Generation (Sampling)
            val decoder = Utf8TokenDecoder()
            val responseBuilder = StringBuilder()
            var tokenCount = 0
            val maxTokens = 256

            while (tokenCount < maxTokens) {
                val nextToken = LlamaCppRuntime.nativeSampleNext(ctxPtr, modelPtr)
                if (nextToken < 0 || LlamaCppRuntime.nativeIsEog(modelPtr, nextToken)) {
                    break
                }
                val piece = decoder.append(checkNotNull(LlamaCppRuntime.nativeTokenPiece(modelPtr, nextToken)))
                responseBuilder.append(piece)

                val stepOk = LlamaCppRuntime.nativeEval(ctxPtr, intArrayOf(nextToken), 1)
                if (!stepOk) break
                tokenCount++
            }

            val finalOutput = responseBuilder.append(decoder.finish()).toString().trim()
            println("Real Qwen Generated Response ($tokenCount tokens):\n$finalOutput")

            // 6.6 Verification of Generated Content
            assertTrue("Model must generate at least 10 new tokens", tokenCount >= 10)
            assertFalse("Generated response must not be empty", finalOutput.isBlank())
            assertFalse("Response must not be a fixed dummy text", finalOutput == "Тестовый ответ")
            assertTrue("Response must contain Russian outdoor terms",
                finalOutput.contains("удочк") || finalOutput.contains("спиннинг") ||
                finalOutput.contains("ловл") || finalOutput.contains("приманк") ||
                finalOutput.contains("снаст")
            )

            // 6.7 Repeated Query Test (Verify context reusability without leak or crash)
            val prompt2 = QwenTokenizer.buildChatPrompt(systemPrompt, "Кратко: что лучше для новичка?", "")
            val tokens2 = LlamaCppRuntime.nativeTokenize(modelPtr, prompt2.encodeToByteArray())
            val eval2Ok = LlamaCppRuntime.nativeEval(ctxPtr, tokens2, tokens2.size)
            assertTrue("Repeated nativeEval must succeed", eval2Ok)

        } finally {
            // 6.8 Resource Cleanup
            LlamaCppRuntime.nativeFreeContext(ctxPtr)
            LlamaCppRuntime.nativeFreeModel(modelPtr)
            println("=== Real Qwen Inference Completed and Memory Cleaned Up ===")
        }
    }
}
