#include <jni.h>
#include <android/log.h>
#include <string>
#include <vector>
#include <chrono>

#include "llama.h"

#define TAG "FareekLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static llama_model * g_model = nullptr;
static const llama_vocab * g_vocab = nullptr;
static int g_last_tokens = 0;
static long long g_last_ms = 0;

extern "C" JNIEXPORT jboolean JNICALL
Java_com_moaz_fareek_LocalBrain_nativeLoad(JNIEnv * env, jobject, jstring jpath) {
    if (g_model != nullptr) return JNI_TRUE;

    const char * raw = env->GetStringUTFChars(jpath, nullptr);
    std::string path = raw ? std::string(raw) : std::string();
    if (raw) env->ReleaseStringUTFChars(jpath, raw);
    if (path.empty()) return JNI_FALSE;

    llama_backend_init();
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;

    g_model = llama_model_load_from_file(path.c_str(), mp);
    if (g_model == nullptr) {
        LOGE("failed to load model: %s", path.c_str());
        return JNI_FALSE;
    }
    g_vocab = llama_model_get_vocab(g_model);
    LOGI("model loaded: %s", path.c_str());
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_moaz_fareek_LocalBrain_nativeReady(JNIEnv *, jobject) {
    return (g_model != nullptr && g_vocab != nullptr) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_moaz_fareek_LocalBrain_nativeGenerate(JNIEnv * env, jobject, jstring jprompt, jint maxTokens, jint threads, jint nCtx) {
    if (g_model == nullptr || g_vocab == nullptr) return env->NewStringUTF("");

    const char * raw = env->GetStringUTFChars(jprompt, nullptr);
    std::string prompt = raw ? std::string(raw) : std::string();
    if (raw) env->ReleaseStringUTFChars(jprompt, raw);
    if (prompt.empty()) return env->NewStringUTF("");

    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = (uint32_t) (nCtx > 0 ? nCtx : 2048);
    cp.n_batch = 512;
    cp.n_threads = threads > 0 ? threads : 4;

    llama_context * ctx = llama_init_from_model(g_model, cp);
    if (ctx == nullptr) {
        LOGE("failed to create context");
        return env->NewStringUTF("");
    }

    const int32_t text_len = (int32_t) prompt.size();
    int32_t n = -llama_tokenize(g_vocab, prompt.c_str(), text_len, nullptr, 0, false, true);
    if (n <= 0) {
        LOGE("tokenize sizing failed: %d", n);
        llama_free(ctx);
        return env->NewStringUTF("");
    }
    std::vector<llama_token> tokens((size_t) n);
    if (llama_tokenize(g_vocab, prompt.c_str(), text_len, tokens.data(), n, false, true) < 0) {
        LOGE("tokenize failed");
        llama_free(ctx);
        return env->NewStringUTF("");
    }

    llama_sampler * smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(smpl, llama_sampler_init_greedy());

    std::string out;
    int produced = 0;
    const auto started = std::chrono::steady_clock::now();
    const int limit = maxTokens > 0 ? maxTokens : 128;
    for (int i = 0; i < limit; i++) {
        llama_batch batch = llama_batch_get_one(tokens.data(), (int32_t) tokens.size());
        if (llama_decode(ctx, batch) != 0) {
            LOGE("decode failed at step %d", i);
            break;
        }
        llama_token id = llama_sampler_sample(smpl, ctx, -1);
        if (llama_vocab_is_eog(g_vocab, id)) break;
        char buf[512];
        int32_t np = llama_token_to_piece(g_vocab, id, buf, (int32_t) sizeof(buf), 0, false);
        if (np > 0) out.append(buf, (size_t) np);
        produced++;
        tokens.assign(1, id);
    }

    const auto ended = std::chrono::steady_clock::now();
    g_last_ms = (long long) std::chrono::duration_cast<std::chrono::milliseconds>(ended - started).count();
    g_last_tokens = produced;

    llama_sampler_free(smpl);
    llama_free(ctx);
    LOGI("generated %zu chars, %d tokens, %lld ms", out.size(), produced, g_last_ms);
    return env->NewStringUTF(out.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_moaz_fareek_LocalBrain_nativeFree(JNIEnv *, jobject) {
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
        g_vocab = nullptr;
    }
    llama_backend_free();
}

extern "C" JNIEXPORT jint JNICALL
Java_com_moaz_fareek_LocalBrain_nativeLastTokens(JNIEnv *, jobject) {
    return (jint) g_last_tokens;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_moaz_fareek_LocalBrain_nativeLastMillis(JNIEnv *, jobject) {
    return (jlong) g_last_ms;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_moaz_fareek_LocalBrain_nativeFormatChat(JNIEnv * env, jobject, jstring jsystem, jstring juser) {
    if (g_model == nullptr) return env->NewStringUTF("");

    const char * sraw = env->GetStringUTFChars(jsystem, nullptr);
    const char * uraw = env->GetStringUTFChars(juser, nullptr);
    std::string sys = sraw ? std::string(sraw) : std::string();
    std::string usr = uraw ? std::string(uraw) : std::string();
    if (sraw) env->ReleaseStringUTFChars(jsystem, sraw);
    if (uraw) env->ReleaseStringUTFChars(juser, uraw);

    const char * tmpl = llama_model_chat_template(g_model, nullptr);
    if (tmpl == nullptr) return env->NewStringUTF("");

    llama_chat_message msgs[2];
    msgs[0].role = "system";
    msgs[0].content = sys.c_str();
    msgs[1].role = "user";
    msgs[1].content = usr.c_str();

    std::vector<char> buf(sys.size() + usr.size() + 2048);
    int32_t n = llama_chat_apply_template(tmpl, msgs, 2, true, buf.data(), (int32_t) buf.size());
    if (n > (int32_t) buf.size()) {
        buf.resize((size_t) n + 1);
        n = llama_chat_apply_template(tmpl, msgs, 2, true, buf.data(), (int32_t) buf.size());
    }
    if (n <= 0) return env->NewStringUTF("");
    return env->NewStringUTF(std::string(buf.data(), (size_t) n).c_str());
}
