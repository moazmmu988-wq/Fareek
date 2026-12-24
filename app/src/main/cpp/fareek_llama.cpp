#include <jni.h>
#include <android/log.h>
#include <string>

#include "fareek_core.h"
#include "llama.h"

#define TAG "FareekLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static llama_model * g_model = nullptr;

static std::string jstr(JNIEnv * env, jstring s) {
    if (s == nullptr) return std::string();
    const char * raw = env->GetStringUTFChars(s, nullptr);
    std::string out = raw ? std::string(raw) : std::string();
    if (raw) env->ReleaseStringUTFChars(s, raw);
    return out;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_moaz_fareek_LocalBrain_nativeLoad(JNIEnv * env, jobject, jstring jpath) {
    if (g_model != nullptr) return JNI_TRUE;
    const std::string path = jstr(env, jpath);
    if (path.empty()) return JNI_FALSE;

    llama_backend_init();
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path.c_str(), mp);
    if (g_model == nullptr) {
        LOGE("model load failed: %s", path.c_str());
        return JNI_FALSE;
    }
    LOGI("model loaded: %s", path.c_str());
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_moaz_fareek_LocalBrain_nativeReady(JNIEnv *, jobject) {
    return g_model != nullptr ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_moaz_fareek_LocalBrain_nativeGenerate(JNIEnv * env, jobject, jstring jprompt, jint maxTokens, jint threads, jint nCtx) {
    const std::string prompt = jstr(env, jprompt);
    FareekResult r;
    if (g_model == nullptr) {
        r.error = "الموديل مش محمّل";
        r.stage = "model";
    } else if (prompt.empty()) {
        r.error = "البرومبت فاضي";
        r.stage = "prompt";
    } else {
        r = fareek_generate(g_model, prompt.c_str(), (int) prompt.size(),
                            maxTokens > 0 ? maxTokens : 128, threads, nCtx > 0 ? nCtx : 2048);
    }
    LOGI("generate ok=%d stage=%s prompt=%d gen=%d ms=%lld trunc=%d err=%s",
         (int) r.ok, r.stage.c_str(), r.prompt_tokens, r.gen_tokens, r.ms, (int) r.truncated, r.error.c_str());
    return env->NewStringUTF(fareek_result_json(r).c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_moaz_fareek_LocalBrain_nativeFormatChat(JNIEnv * env, jobject, jstring jsystem, jstring juser) {
    if (g_model == nullptr) return env->NewStringUTF("");
    const std::string sys = jstr(env, jsystem);
    const std::string usr = jstr(env, juser);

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

extern "C" JNIEXPORT void JNICALL
Java_com_moaz_fareek_LocalBrain_nativeFree(JNIEnv *, jobject) {
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    llama_backend_free();
}
