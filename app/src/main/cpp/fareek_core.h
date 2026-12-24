// منطق التوليد المشترك بين التطبيق (JNI) واختبار الـCI على السيرفر.
#pragma once

#include <chrono>
#include <string>
#include <vector>

#include "llama.h"

struct FareekResult {
    bool ok = false;
    std::string text;
    std::string error;
    std::string stage;
    int prompt_tokens = 0;
    int gen_tokens = 0;
    long long ms = 0;
    bool truncated = false;
};

// نفس الدالة اللي في examples/simple من llama.cpp (v1.2.0)
static void fareek_batch_set_tokens(llama_batch_ext * batch, const llama_token * tokens, int32_t n_tokens, llama_pos pos_0) {
    llama_batch_ext_clear(batch);
    for (int32_t i = 0; i < n_tokens; ++i) {
        const int32_t idx = llama_batch_ext_add_token(batch, 0, tokens[i]);
        const llama_pos pos = pos_0 + i;
        llama_batch_ext_set_pos(batch, idx, &pos);
    }
    llama_batch_ext_set_output_logits(batch, n_tokens - 1, true);
}

// بيولّد من موديل محمّل بالفعل. لازم يكون اسمه مختلف عن أي رمز في llama.h
static FareekResult fareek_generate(llama_model * model, const char * prompt_c, int prompt_len,
                                    int max_tokens, int threads, int n_ctx) {
    FareekResult r;
    if (model == nullptr) {
        r.error = "الموديل مش محمّل";
        r.stage = "model";
        return r;
    }
    const llama_vocab * vocab = llama_model_get_vocab(model);

    // 1) توكنزة البرومبت
    const int32_t n_prompt = -llama_tokenize(vocab, prompt_c, prompt_len, nullptr, 0, true, true);
    if (n_prompt <= 0) {
        r.error = "فشل قياس طول البرومبت (" + std::to_string(n_prompt) + ")";
        r.stage = "tokenize_size";
        return r;
    }
    std::vector<llama_token> tokens((size_t) n_prompt);
    if (llama_tokenize(vocab, prompt_c, prompt_len, tokens.data(), n_prompt, true, true) < 0) {
        r.error = "فشل تحويل البرومبت لتوكنز";
        r.stage = "tokenize";
        return r;
    }
    r.prompt_tokens = n_prompt;

    // 2) قص البرومبت لو أطول من السياق (بنحتفظ بآخر التوكنز: فيها التعليمات والشجرة)
    const int budget = n_ctx - max_tokens;
    if (n_prompt > budget) {
        const int keep = budget > 32 ? budget : 32;
        std::vector<llama_token> cut(tokens.end() - keep, tokens.end());
        tokens.swap(cut);
        r.truncated = true;
        r.prompt_tokens = (int) tokens.size();
    }

    // 3) سياق جديد لكل قرار (مفيش حالة قديمة تتسرّب)
    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = (uint32_t) n_ctx;
    ctx_params.n_batch = (uint32_t) (tokens.size() > 0 ? tokens.size() : 1);
    ctx_params.n_threads = threads > 0 ? threads : 4;
    ctx_params.no_perf = false;

    llama_context * ctx = llama_init_from_model(model, ctx_params);
    if (ctx == nullptr) {
        r.error = "فشل إنشاء السياق (الرام؟)";
        r.stage = "context";
        return r;
    }

    auto sparams = llama_sampler_chain_default_params();
    sparams.no_perf = false;
    llama_sampler * smpl = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(smpl, llama_sampler_init_greedy());

    llama_batch_ext * batch = llama_batch_ext_init(ctx);
    if (batch == nullptr) {
        llama_sampler_free(smpl);
        llama_free(ctx);
        r.error = "فشل إنشاء الـbatch";
        r.stage = "batch";
        return r;
    }

    int n_tokens = (int) tokens.size();
    fareek_batch_set_tokens(batch, tokens.data(), n_tokens, 0);

    if (llama_model_has_encoder(model)) {
        if (llama_process(ctx, LLAMA_PROCESS_TYPE_ENCODE, batch) != 0) {
            llama_batch_ext_free(batch);
            llama_sampler_free(smpl);
            llama_free(ctx);
            r.error = "فشل تشغيل الإنكودر";
            r.stage = "encode";
            return r;
        }
        llama_token start = llama_model_decoder_start_token(model);
        if (start == LLAMA_TOKEN_NULL) start = llama_vocab_bos(vocab);
        fareek_batch_set_tokens(batch, &start, 1, 0);
        n_tokens = 1;
    }

    const auto started = std::chrono::steady_clock::now();
    int n_pos = 0;
    int produced = 0;
    const int limit = max_tokens > 0 ? max_tokens : 128;

    for (int step = 0; step < limit; step++) {
        if (llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) {
            r.error = "فشل الديكود عند الخطوة " + std::to_string(step) +
                      " (برومبت " + std::to_string(n_tokens) + " توكن)";
            r.stage = "decode";
            break;
        }
        n_pos += n_tokens;

        llama_token id = llama_sampler_sample(smpl, ctx, -1);
        if (id == LLAMA_TOKEN_NULL) {
            r.error = "السامبلر مرجّعش توكن";
            r.stage = "sample";
            break;
        }
        if (llama_vocab_is_eog(vocab, id)) {
            r.ok = true;
            break;
        }
        char buf[512];
        int32_t np = llama_token_to_piece(vocab, id, buf, (int32_t) sizeof(buf), 0, true);
        if (np < 0) {
            r.error = "فشل تحويل التوكن لنص";
            r.stage = "detokenize";
            break;
        }
        r.text.append(buf, (size_t) np);
        produced++;
        fareek_batch_set_tokens(batch, &id, 1, n_pos);
        n_tokens = 1;
        r.ok = true;
    }

    const auto ended = std::chrono::steady_clock::now();
    r.ms = (long long) std::chrono::duration_cast<std::chrono::milliseconds>(ended - started).count();
    r.gen_tokens = produced;
    if (r.text.empty() && r.error.empty()) {
        r.error = "الموديل خلص من غير ما يطلع أي توكن (حد التوكنز " + std::to_string(limit) + ")";
        r.stage = "empty";
        r.ok = false;
    }

    llama_batch_ext_free(batch);
    llama_sampler_free(smpl);
    llama_free(ctx);
    return r;
}

static std::string fareek_json_escape(const std::string & in) {
    std::string out;
    out.reserve(in.size() + 16);
    for (char c : in) {
        switch (c) {
            case '"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\n': out += "\\n"; break;
            case '\r': out += "\\r"; break;
            case '\t': out += "\\t"; break;
            default:
                if ((unsigned char) c < 0x20) out += ' ';
                else out += c;
        }
    }
    return out;
}

static std::string fareek_result_json(const FareekResult & r) {
    std::string j = "{";
    j += "\"ok\":" + std::string(r.ok ? "true" : "false");
    j += ",\"text\":\"" + fareek_json_escape(r.text) + "\"";
    j += ",\"error\":\"" + fareek_json_escape(r.error) + "\"";
    j += ",\"stage\":\"" + fareek_json_escape(r.stage) + "\"";
    j += ",\"promptTokens\":" + std::to_string(r.prompt_tokens);
    j += ",\"genTokens\":" + std::to_string(r.gen_tokens);
    j += ",\"ms\":" + std::to_string(r.ms);
    j += ",\"truncated\":" + std::string(r.truncated ? "true" : "false");
    j += "}";
    return j;
}
