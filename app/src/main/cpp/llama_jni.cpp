#include <jni.h>
#include <string>
#include <vector>
#include <cstring>
#include <cmath>
#include <mutex>
#include <atomic>
#include <memory>
#include <unordered_map>

#if defined(__ANDROID__)
#include <android/log.h>
#define TAG "DikoraLlamaJni"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__)
#else
#include <cstdio>
#define TAG "DikoraLlamaJni"
#define LOGI(...) do { printf("[INFO] " __VA_ARGS__); printf("\n"); fflush(stdout); } while(0)
#define LOGE(...) do { fprintf(stderr, "[ERROR] " __VA_ARGS__); fprintf(stderr, "\n"); fflush(stderr); } while(0)
#define LOGW(...) do { fprintf(stderr, "[WARN] " __VA_ARGS__); fprintf(stderr, "\n"); fflush(stderr); } while(0)
#endif

// Upstream official llama.cpp header
#include "llama.h"
#include "inference_policy.h"

namespace {
    // Thread safety & Lifecycle locks
    std::once_flag g_init_flag;
    std::mutex g_lifecycle_mutex; // Coarse-grained serialization for create/destroy operations
    std::mutex g_registry_mutex;  // Fine-grained lock protecting map lookups and handle generation
    std::mutex g_inference_mutex; // Lock protecting concurrent calls into llama.cpp C-engine

    int64_t g_next_handle_id = 1000;

    struct ModelEntry {
        int64_t handle = 0;
        llama_model* model = nullptr;
        std::atomic<bool> is_closing{false};
        std::atomic<bool> has_counter_corruption{false};
        std::atomic<int32_t> live_contexts{0};
    };

    struct ContextEntry {
        int64_t handle = 0;
        int64_t model_handle = 0;
        std::shared_ptr<ModelEntry> model_entry; // Strong reference keeps ModelEntry allocated
        llama_context* ctx = nullptr;
        int context_capacity = 0;
        int consumed_tokens = 0;
        bool decode_failed = false;
        float repeat_penalty = 1.15f;
        std::vector<int32_t> recent_tokens;
    };

    std::unordered_map<int64_t, std::shared_ptr<ModelEntry>> g_model_registry;
    std::unordered_map<int64_t, std::shared_ptr<ContextEntry>> g_context_registry;

    // RAII Deleters ensuring exception safety for llama.cpp pointers
    struct LlamaModelDeleter {
        void operator()(llama_model* m) const {
            if (m) {
                std::lock_guard<std::mutex> lock(g_inference_mutex);
                llama_model_free(m);
            }
        }
    };
    using UniqueLlamaModel = std::unique_ptr<llama_model, LlamaModelDeleter>;

    struct LlamaContextDeleter {
        void operator()(llama_context* c) const {
            if (c) {
                std::lock_guard<std::mutex> lock(g_inference_mutex);
                llama_free(c);
            }
        }
    };
    using UniqueLlamaContext = std::unique_ptr<llama_context, LlamaContextDeleter>;

    // RAII helper for JNI strings: guarantees ReleaseStringUTFChars on any exit or exception
    class ScopedUtfString {
    public:
        ScopedUtfString(JNIEnv* env, jstring jstr) : m_env(env), m_jstr(jstr), m_chars(nullptr) {
            if (m_env && m_jstr) {
                m_chars = m_env->GetStringUTFChars(m_jstr, nullptr);
            }
        }
        ~ScopedUtfString() {
            if (m_env && m_jstr && m_chars) {
                m_env->ReleaseStringUTFChars(m_jstr, m_chars);
            }
        }
        ScopedUtfString(const ScopedUtfString&) = delete;
        ScopedUtfString& operator=(const ScopedUtfString&) = delete;
        const char* c_str() const { return m_chars; }
        explicit operator bool() const { return m_chars != nullptr; }
    private:
        JNIEnv* m_env;
        jstring m_jstr;
        const char* m_chars;
    };

    // RAII helper for JNI int arrays: guarantees ReleaseIntArrayElements on any exit or exception
    class ScopedIntArrayElements {
    public:
        ScopedIntArrayElements(JNIEnv* env, jintArray jarr, jint mode = JNI_ABORT)
            : m_env(env), m_jarr(jarr), m_elems(nullptr), m_mode(mode) {
            if (m_env && m_jarr) {
                m_elems = m_env->GetIntArrayElements(m_jarr, nullptr);
            }
        }
        ~ScopedIntArrayElements() {
            if (m_env && m_jarr && m_elems) {
                m_env->ReleaseIntArrayElements(m_jarr, m_elems, m_mode);
            }
        }
        ScopedIntArrayElements(const ScopedIntArrayElements&) = delete;
        ScopedIntArrayElements& operator=(const ScopedIntArrayElements&) = delete;
        jint* data() const { return m_elems; }
        explicit operator bool() const { return m_elems != nullptr; }
    private:
        JNIEnv* m_env;
        jintArray m_jarr;
        jint* m_elems;
        jint m_mode;
    };

    std::shared_ptr<ModelEntry> get_model(int64_t handle) {
        if (handle <= 0) return nullptr;
        std::lock_guard<std::mutex> lock(g_registry_mutex);
        auto it = g_model_registry.find(handle);
        return (it != g_model_registry.end()) ? it->second : nullptr;
    }

    std::shared_ptr<ContextEntry> get_context(int64_t handle) {
        if (handle <= 0) return nullptr;
        std::lock_guard<std::mutex> lock(g_registry_mutex);
        auto it = g_context_registry.find(handle);
        return (it != g_context_registry.end()) ? it->second : nullptr;
    }
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeInit(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jstring /* nativeLibDir */
) {
    try {
        std::call_once(g_init_flag, []() {
            LOGI("Initializing llama.cpp backend runtime...");
            llama_backend_init();
            LOGI("llama.cpp backend runtime initialized successfully.");
        });
        return JNI_TRUE;
    } catch (...) {
        return JNI_FALSE;
    }
}

JNIEXPORT jlong JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeLoadModel(
    JNIEnv *env,
    jobject /* thiz */,
    jstring modelPath,
    jint /* nThreads */,
    jint /* nCtx */
) {
    try {
        if (!modelPath) {
            LOGE("Cannot load model: modelPath is null");
            return 0;
        }

        ScopedUtfString path(env, modelPath);
        if (!path) {
            LOGE("Failed to extract UTF chars for model path");
            return 0;
        }

        LOGI("Loading GGUF model from path: %s", path.c_str());

        std::call_once(g_init_flag, []() {
            LOGI("Ensuring llama.cpp backend runtime is initialized...");
            llama_backend_init();
        });

        struct llama_model_params params = llama_model_default_params();
        params.use_mmap = true; // Essential for Android memory mapping
        params.use_mlock = false;
        params.check_tensors = true;

        std::lock_guard<std::mutex> life_lock(g_lifecycle_mutex);

        UniqueLlamaModel model;
        {
            std::lock_guard<std::mutex> lock(g_inference_mutex);
            model.reset(llama_model_load_from_file(path.c_str(), params));
        }

        if (!model) {
            LOGE("Failed to load llama model from file.");
            return 0;
        }

        auto entry = std::make_shared<ModelEntry>();
        int64_t handle = 0;
        {
            std::lock_guard<std::mutex> lock(g_registry_mutex);
            handle = ++g_next_handle_id;
            entry->handle = handle;
            g_model_registry[handle] = entry;
            entry->model = model.release(); // Ownership safely transferred to ModelEntry
        }

        LOGI("GGUF model loaded successfully. Assigned safe handle: %lld", (long long)handle);
        return handle;
    } catch (const std::exception& e) {
        LOGE("Exception in nativeLoadModel: %s", e.what());
        return 0;
    } catch (...) {
        LOGE("Unknown exception in nativeLoadModel");
        return 0;
    }
}

JNIEXPORT jlong JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeCreateContext(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong modelHandle,
    jint nCtx,
    jint nThreads
) {
    try {
        std::lock_guard<std::mutex> life_lock(g_lifecycle_mutex);

        auto modelEntry = get_model(modelHandle);
        if (!modelEntry || modelEntry->is_closing.load()) {
            LOGE("Cannot create context: model handle %lld is invalid or closing", (long long)modelHandle);
            return 0;
        }

        if (nCtx < 0 || nCtx > dikora::max_context_tokens || nThreads < 0 || nThreads > dikora::max_threads) return 0;
        struct llama_context_params ctx_params = llama_context_default_params();
        ctx_params.n_ctx = static_cast<uint32_t>(nCtx > 0 ? nCtx : 1024);
        ctx_params.n_batch = ctx_params.n_ctx;
        ctx_params.n_threads = nThreads > 0 ? nThreads : 4;
        ctx_params.n_threads_batch = ctx_params.n_threads;
        ctx_params.logits_all = false;

        UniqueLlamaContext ctx;
        {
            std::lock_guard<std::mutex> lock(g_inference_mutex);
            // TOCTOU check under lock: model pointer must be valid and model not closing
            if (modelEntry->is_closing.load() || !modelEntry->model) {
                LOGE("Cannot create context: model handle %lld is closing or native pointer is null", (long long)modelHandle);
                return 0;
            }
            ctx.reset(llama_new_context_with_model(modelEntry->model, ctx_params));
        }

        if (!ctx) {
            LOGE("Failed to create llama context from model handle %lld", (long long)modelHandle);
            return 0;
        }

        auto ctxEntry = std::make_shared<ContextEntry>();
        ctxEntry->context_capacity = static_cast<int>(ctx_params.n_ctx);
        ctxEntry->recent_tokens.reserve(64);
        int64_t handle = 0;
        {
            std::lock_guard<std::mutex> lock(g_registry_mutex);
            handle = ++g_next_handle_id;
            ctxEntry->handle = handle;
            ctxEntry->model_handle = modelHandle;
            ctxEntry->model_entry = modelEntry; // Strong reference keeps ModelEntry allocated
            g_context_registry[handle] = ctxEntry;
            ctxEntry->ctx = ctx.release(); // Ownership safely transferred to ContextEntry
            modelEntry->live_contexts.fetch_add(1, std::memory_order_relaxed);
        }

        LOGI("Created llama context with n_ctx=%u, n_threads=%d. Assigned safe handle: %lld (model %lld, live contexts: %d)",
             ctx_params.n_ctx, ctx_params.n_threads, (long long)handle, (long long)modelHandle, modelEntry->live_contexts.load());
        return handle;
    } catch (const std::exception& e) {
        LOGE("Exception in nativeCreateContext: %s", e.what());
        return 0;
    } catch (...) {
        LOGE("Unknown exception in nativeCreateContext");
        return 0;
    }
}

JNIEXPORT jintArray JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenize(
    JNIEnv *env,
    jobject /* thiz */,
    jlong modelHandle,
    jstring text
) {
    try {
        auto modelEntry = get_model(modelHandle);
        if (!modelEntry || !text || modelEntry->is_closing.load()) return env->NewIntArray(0);

        ScopedUtfString prompt(env, text);
        if (!prompt) return env->NewIntArray(0);

        const auto byte_length = strlen(prompt.c_str());
        if (byte_length > 262144) return env->NewIntArray(0);
        int32_t prompt_len = static_cast<int32_t>(byte_length);
        std::vector<llama_token> tokens(prompt_len + 32);

        int32_t n_tokens = 0;
        {
            std::lock_guard<std::mutex> lock(g_inference_mutex);
            // TOCTOU check under lock: verify pointer and closing state
            if (modelEntry->is_closing.load() || !modelEntry->model) {
                return env->NewIntArray(0);
            }
            n_tokens = llama_tokenize(modelEntry->model, prompt.c_str(), prompt_len, tokens.data(), static_cast<int32_t>(tokens.size()), true, true);
            if (n_tokens < 0) {
                if (n_tokens < -262144) return env->NewIntArray(0);
                tokens.resize(-n_tokens);
                n_tokens = llama_tokenize(modelEntry->model, prompt.c_str(), prompt_len, tokens.data(), static_cast<int32_t>(tokens.size()), true, true);
            }
        }

        if (n_tokens <= 0 || static_cast<size_t>(n_tokens) > tokens.size()) {
            return env->NewIntArray(0);
        }

        jintArray result = env->NewIntArray(n_tokens);
        if (!result) {
            LOGE("OutOfMemory allocating JNI int array for tokens");
            return nullptr;
        }
        env->SetIntArrayRegion(result, 0, n_tokens, reinterpret_cast<const jint *>(tokens.data()));
        return result;
    } catch (const std::exception& e) {
        LOGE("Exception in nativeTokenize: %s", e.what());
        return env->NewIntArray(0);
    } catch (...) {
        LOGE("Unknown exception in nativeTokenize");
        return env->NewIntArray(0);
    }
}

JNIEXPORT jboolean JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeEval(
    JNIEnv *env,
    jobject /* thiz */,
    jlong ctxHandle,
    jintArray tokens,
    jint nTokens
) {
    try {
        auto ctxEntry = get_context(ctxHandle);
        if (!ctxEntry || !tokens || nTokens <= 0 || nTokens > env->GetArrayLength(tokens)) return JNI_FALSE;
        if (ctxEntry->model_entry && ctxEntry->model_entry->is_closing.load()) {
            LOGW("nativeEval rejected: parent model is closing");
            return JNI_FALSE;
        }

        ScopedIntArrayElements tokenArr(env, tokens, JNI_ABORT);
        if (!tokenArr) {
            LOGE("Failed to get IntArrayElements for eval");
            return JNI_FALSE;
        }

        int32_t ret = -1;
        {
            std::lock_guard<std::mutex> lock(g_inference_mutex);
            // DEF-1 TOCTOU check: verify pointer and closing state under g_inference_mutex
            if ((ctxEntry->model_entry && ctxEntry->model_entry->is_closing.load()) || !ctxEntry->ctx) {
                LOGW("nativeEval aborted: context %lld was already freed or model is closing", (long long)ctxHandle);
                return JNI_FALSE;
            }
            if (ctxEntry->decode_failed || !ctxEntry->model_entry || !ctxEntry->model_entry->model ||
                !dikora::valid_batch(nTokens, env->GetArrayLength(tokens), ctxEntry->consumed_tokens, ctxEntry->context_capacity)) return JNI_FALSE;
            const int vocab = llama_n_vocab(ctxEntry->model_entry->model);
            for (jint i = 0; i < nTokens; ++i) {
                if (!dikora::valid_token(tokenArr.data()[i], vocab)) return JNI_FALSE;
            }
            llama_context* ctx = ctxEntry->ctx;
            struct llama_batch batch = llama_batch_get_one(reinterpret_cast<llama_token *>(tokenArr.data()), nTokens);
            // Treat a failed/throwing decode as unusable: the KV cache may have changed.
            ctxEntry->decode_failed = true;
            ret = llama_decode(ctx, batch);
            if (ret == 0) {
                const int start = std::max(0, nTokens - 64);
                const size_t keep = static_cast<size_t>(64 - (nTokens - start));
                if (ctxEntry->recent_tokens.size() > keep) {
                    ctxEntry->recent_tokens.erase(ctxEntry->recent_tokens.begin(), ctxEntry->recent_tokens.end() - keep);
                }
                for (jint i = start; i < nTokens; ++i) ctxEntry->recent_tokens.push_back(tokenArr.data()[i]);
                ctxEntry->consumed_tokens += nTokens;
                ctxEntry->decode_failed = false;
            }
        }

        return ret == 0 ? JNI_TRUE : JNI_FALSE;
    } catch (const std::exception& e) {
        LOGE("Exception in nativeEval: %s", e.what());
        return JNI_FALSE;
    } catch (...) {
        LOGE("Unknown exception in nativeEval");
        return JNI_FALSE;
    }
}

JNIEXPORT jint JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeSampleNext(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong ctxHandle,
    jlong modelHandle
) {
    try {
        auto ctxEntry = get_context(ctxHandle);
        if (!ctxEntry) return -1;

        // Cross-model safety verification: ctxHandle must match modelHandle
        if (modelHandle != 0 && ctxEntry->model_handle != modelHandle) {
            LOGE("Cross-model mismatch in nativeSampleNext: context %lld belongs to model %lld, but caller passed model %lld",
                 (long long)ctxHandle, (long long)ctxEntry->model_handle, (long long)modelHandle);
            return -1;
        }

        // Always use the canonical model_entry bound to this context
        auto modelEntry = ctxEntry->model_entry;
        if (!modelEntry) {
            modelEntry = get_model(ctxEntry->model_handle);
        }
        if (!modelEntry) return -1;
        if (modelEntry->is_closing.load()) {
            LOGW("nativeSampleNext rejected: parent model is closing");
            return -1;
        }

        std::lock_guard<std::mutex> lock(g_inference_mutex);
        // DEF-2 TOCTOU check: verify both pointers and closing state under g_inference_mutex
        if (modelEntry->is_closing.load() || !ctxEntry->ctx || !modelEntry->model) {
            LOGW("nativeSampleNext aborted: context or model was already freed, or model is closing");
            return -1;
        }

        llama_context* ctx = ctxEntry->ctx;
        llama_model* model = modelEntry->model;

        int32_t n_vocab = llama_n_vocab(model);
        if (n_vocab <= 0) return -1;

        if (ctxEntry->decode_failed || ctxEntry->consumed_tokens == 0 ||
            ctxEntry->consumed_tokens >= ctxEntry->context_capacity) return -1;
        const float* logits = llama_get_logits_ith(ctx, -1);
        // Only successfully decoded tokens enter recent_tokens; sampling alone cannot mutate history.
        return static_cast<jint>(dikora::best_token(logits, n_vocab, ctxEntry->recent_tokens, ctxEntry->repeat_penalty));
    } catch (const std::exception& e) {
        LOGE("Exception in nativeSampleNext: %s", e.what());
        return -1;
    } catch (...) {
        LOGE("Unknown exception in nativeSampleNext");
        return -1;
    }
}

JNIEXPORT jstring JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeTokenToStr(
    JNIEnv *env,
    jobject /* thiz */,
    jlong modelHandle,
    jint token
) {
    try {
        auto modelEntry = get_model(modelHandle);
        if (!modelEntry || modelEntry->is_closing.load()) return env->NewStringUTF("");

        char pieceBuf[256];
        int32_t written = 0;
        {
            std::lock_guard<std::mutex> lock(g_inference_mutex);
            // DEF-3 TOCTOU check: verify model pointer and closing state under g_inference_mutex
            if (modelEntry->is_closing.load() || !modelEntry->model) {
                LOGW("nativeTokenToStr aborted: model %lld was already freed or closing", (long long)modelHandle);
                return env->NewStringUTF("");
            }
            llama_model* model = modelEntry->model;
            if (!dikora::valid_token(token, llama_n_vocab(model))) return env->NewStringUTF("");
            written = llama_token_to_piece(model, static_cast<llama_token>(token), pieceBuf, sizeof(pieceBuf) - 1, 0, true);
        }

        if (written < 0) {
            if (written < -65536) return env->NewStringUTF("");
            int32_t reqLen = -written + 1;
            std::vector<char> dynBuf(reqLen);
            {
                std::lock_guard<std::mutex> lock(g_inference_mutex);
                if (modelEntry->is_closing.load() || !modelEntry->model) {
                    return env->NewStringUTF("");
                }
                written = llama_token_to_piece(modelEntry->model, static_cast<llama_token>(token), dynBuf.data(), reqLen - 1, 0, true);
            }
            if (written > 0 && written < reqLen) {
                dynBuf[written] = '\0';
                return env->NewStringUTF(dynBuf.data());
            }
            return env->NewStringUTF("");
        }

        pieceBuf[written < static_cast<int32_t>(sizeof(pieceBuf)) ? written : sizeof(pieceBuf) - 1] = '\0';
        return env->NewStringUTF(pieceBuf);
    } catch (const std::exception& e) {
        LOGE("Exception in nativeTokenToStr: %s", e.what());
        return env->NewStringUTF("");
    } catch (...) {
        LOGE("Unknown exception in nativeTokenToStr");
        return env->NewStringUTF("");
    }
}

JNIEXPORT jboolean JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeIsEog(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong modelHandle,
    jint token
) {
    try {
        auto modelEntry = get_model(modelHandle);
        if (!modelEntry || modelEntry->is_closing.load()) return JNI_TRUE;

        std::lock_guard<std::mutex> lock(g_inference_mutex);
        // TOCTOU check under lock: verify pointer and closing state
        if (modelEntry->is_closing.load() || !modelEntry->model) return JNI_TRUE;

        if (!dikora::valid_token(token, llama_n_vocab(modelEntry->model))) return JNI_TRUE;
        // Canonical verification via upstream llama.cpp model vocab
        if (llama_token_is_eog(modelEntry->model, static_cast<llama_token>(token))) {
            return JNI_TRUE;
        }

        // Additional check for model's dynamic EOT (End of Turn) token if defined in GGUF
        llama_token eotToken = llama_token_eot(modelEntry->model);
        if (eotToken != -1 && static_cast<llama_token>(token) == eotToken) {
            return JNI_TRUE;
        }

        return JNI_FALSE;
    } catch (...) {
        return JNI_TRUE;
    }
}

JNIEXPORT void JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeContext(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong ctxHandle
) {
    try {
        if (ctxHandle <= 0) return;

        std::lock_guard<std::mutex> life_lock(g_lifecycle_mutex);

        std::shared_ptr<ContextEntry> entry;
        {
            std::lock_guard<std::mutex> lock(g_registry_mutex);
            auto it = g_context_registry.find(ctxHandle);
            if (it != g_context_registry.end()) {
                entry = it->second;
                g_context_registry.erase(it);
            }
        }

        if (entry) {
            std::lock_guard<std::mutex> lock(g_inference_mutex);
            if (entry->ctx) {
                LOGI("Freeing llama context handle: %lld", (long long)ctxHandle);
                llama_context* ctxToFree = entry->ctx;
                entry->ctx = nullptr; // Null pointer BEFORE/DURING free under g_inference_mutex
                llama_free(ctxToFree);
                if (entry->model_entry) {
                    int32_t prev = entry->model_entry->live_contexts.fetch_sub(1, std::memory_order_relaxed);
                    if (prev <= 0) {
                        entry->model_entry->has_counter_corruption.store(true);
                        LOGE("CRITICAL CORRUPTION: live_contexts underflow for model %lld (prev=%d <= 0). Model marked corrupted for safety audit.",
                             (long long)entry->model_handle, prev);
                    }
                }
                LOGI("Context handle %lld freed cleanly", (long long)ctxHandle);
            } else {
                LOGW("Context handle %lld was already null (idempotent ignore)", (long long)ctxHandle);
            }
        } else {
            LOGW("Context handle %lld already freed or unknown (idempotent ignore)", (long long)ctxHandle);
        }
    } catch (const std::exception& e) {
        LOGE("Exception in nativeFreeContext: %s", e.what());
    } catch (...) {
        LOGE("Unknown exception in nativeFreeContext");
    }
}

JNIEXPORT void JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeFreeModel(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong modelHandle
) {
    try {
        if (modelHandle <= 0) return;

        std::lock_guard<std::mutex> life_lock(g_lifecycle_mutex);

        std::shared_ptr<ModelEntry> modelEntry;

        {
            std::lock_guard<std::mutex> lock(g_registry_mutex);
            auto it = g_model_registry.find(modelHandle);
            if (it == g_model_registry.end()) {
                LOGW("Model handle %lld already freed or unknown (idempotent ignore)", (long long)modelHandle);
                return;
            }

            modelEntry = it->second;
            modelEntry->is_closing.store(true); // Signal model is closing to block new contexts
        }

        // Step 1: Free child contexts and erase each from g_context_registry only after successful llama_free
        std::vector<std::shared_ptr<ContextEntry>> contextsToFree;
        try {
            std::lock_guard<std::mutex> lock(g_registry_mutex);
            for (auto& pair : g_context_registry) {
                if (pair.second->model_handle == modelHandle) {
                    contextsToFree.push_back(pair.second);
                }
            }
        } catch (const std::exception& e) {
            LOGE("Exception while gathering child contexts for model %lld: %s", (long long)modelHandle, e.what());
        }

        for (auto& ctxEntry : contextsToFree) {
            if (ctxEntry) {
                bool shouldErase = false;
                {
                    std::lock_guard<std::mutex> lock(g_inference_mutex);
                    if (ctxEntry->ctx) {
                        LOGI("Freeing child context %lld before freeing parent model %lld", (long long)ctxEntry->handle, (long long)modelHandle);
                        llama_context* ctxToFree = ctxEntry->ctx;
                        ctxEntry->ctx = nullptr;
                        llama_free(ctxToFree);
                        shouldErase = true;
                        if (modelEntry) {
                            int32_t prev = modelEntry->live_contexts.fetch_sub(1, std::memory_order_relaxed);
                            if (prev <= 0) {
                                modelEntry->has_counter_corruption.store(true);
                                LOGE("CRITICAL CORRUPTION: live_contexts underflow during cleanup on model %lld (prev=%d <= 0).",
                                     (long long)modelHandle, prev);
                            }
                        }
                    } else {
                        // Context pointer is already null: clean up zombie entry from registry without double-free or counter decrement
                        shouldErase = true;
                        LOGW("Context %lld had null native pointer; removing zombie entry from registry.", (long long)ctxEntry->handle);
                    }
                }
                if (shouldErase) {
                    std::lock_guard<std::mutex> lock(g_registry_mutex);
                    g_context_registry.erase(ctxEntry->handle);
                }
            }
        }

        // Step 2: Validate live_contexts and counter integrity before freeing model
        bool modelFreed = false;
        bool modelWasNull = false;
        if (modelEntry) {
            {
                std::lock_guard<std::mutex> lock(g_inference_mutex);

                if (modelEntry->has_counter_corruption.load()) {
                    LOGE("CRITICAL INVARIANT VIOLATION: Model %lld has counter corruption flag set! Refusing unsafe model deallocation. Model preserved in registry.",
                         (long long)modelHandle);
                    return;
                }

                int32_t remaining = modelEntry->live_contexts.load(std::memory_order_relaxed);
                if (remaining > 0) {
                    LOGW("GUARD ACTIVE: Model %lld still reports %d live contexts active! Refusing deallocation. Model remains registered in closing state for recovery.",
                         (long long)modelHandle, remaining);
                    return;
                }

                if (modelEntry->model) {
                    LOGI("Freeing llama model handle: %lld", (long long)modelHandle);
                    llama_model* modelToFree = modelEntry->model;
                    modelEntry->model = nullptr; // Null pointer BEFORE/DURING free under g_inference_mutex
                    llama_model_free(modelToFree);
                    modelFreed = true;
                } else {
                    modelWasNull = true;
                }
            } // g_inference_mutex released here! Lock order preserved!

            // Step 3: Unregister model handle from g_model_registry strictly outside g_inference_mutex
            if (modelFreed || modelWasNull) {
                std::lock_guard<std::mutex> rlock(g_registry_mutex);
                g_model_registry.erase(modelHandle);
                if (modelFreed) {
                    LOGI("Model handle %lld freed cleanly and unregistered", (long long)modelHandle);
                } else {
                    LOGW("Model handle %lld native pointer was already null; unregistered cleanly", (long long)modelHandle);
                }
            }
        }
    } catch (const std::exception& e) {
        LOGE("Exception in nativeFreeModel: %s", e.what());
    } catch (...) {
        LOGE("Unknown exception in nativeFreeModel");
    }
}

JNIEXPORT jstring JNICALL
Java_ru_dikora_app_data_ai_LlamaCppRuntime_nativeGetModelArch(
    JNIEnv *env,
    jobject /* thiz */,
    jlong modelHandle
) {
    try {
        auto modelEntry = get_model(modelHandle);
        if (!modelEntry || modelEntry->is_closing.load()) return env->NewStringUTF("Unknown (Closing Model)");

        char desc[256];
        int32_t res = 0;
        {
            std::lock_guard<std::mutex> lock(g_inference_mutex);
            // TOCTOU check under lock: verify pointer and closing state
            if (modelEntry->is_closing.load() || !modelEntry->model) {
                return env->NewStringUTF("Unknown (Freed or Closing Model)");
            }
            res = llama_model_desc(modelEntry->model, desc, sizeof(desc) - 1);
        }
        if (res > 0) {
            desc[res < static_cast<int32_t>(sizeof(desc)) ? res : sizeof(desc) - 1] = '\0';
            return env->NewStringUTF(desc);
        }
        return env->NewStringUTF("Qwen2ForCausalLM (GGUF)");
    } catch (...) {
        return env->NewStringUTF("Unknown");
    }
}

} // extern "C"
