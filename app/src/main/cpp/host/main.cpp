// اختبار الـCI: بيبني نفس fareek_core.h على السيرفر وبيتأكد إن الموديل بيطلّع توكنز فعلاً.
#include <cstdio>
#include <cstring>
#include <string>

#include "../fareek_core.h"
#include "llama.h"

int main(int argc, char ** argv) {
    if (argc < 2) {
        fprintf(stderr, "usage: fareek_host_test <model.gguf>\n");
        return 2;
    }
    llama_backend_init();
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    llama_model * model = llama_model_load_from_file(argv[1], mp);
    if (model == nullptr) {
        fprintf(stderr, "HOST TEST FAIL: could not load model\n");
        return 1;
    }

    const char * sys = "You are a decision layer. Reply with JSON only.";
    const char * usr = "Goal: pick one action.\nTree:\n0: [WRITE] message box\n1: [TAP] Send\nReply with {\"action\":\"SET_TEXT\",\"node\":0,\"text\":\"@PROMPT\"}";

    const char * tmpl = llama_model_chat_template(model, nullptr);
    std::string prompt;
    if (tmpl != nullptr) {
        llama_chat_message msgs[2];
        msgs[0].role = "system";
        msgs[0].content = sys;
        msgs[1].role = "user";
        msgs[1].content = usr;
        std::vector<char> buf(4096);
        int32_t n = llama_chat_apply_template(tmpl, msgs, 2, true, buf.data(), (int32_t) buf.size());
        if (n > 0 && n < (int32_t) buf.size()) prompt.assign(buf.data(), (size_t) n);
    }
    if (prompt.empty()) {
        prompt = std::string("<|im_start|>system\n") + sys + "<|im_end|>\n<|im_start|>user\n" + usr + "<|im_end|>\n<|im_start|>assistant\n";
        fprintf(stderr, "HOST TEST: no chat template, used ChatML fallback\n");
    }

    FareekResult r = fareek_generate(model, prompt.c_str(), (int) prompt.size(), 48, 4, 1024);
    printf("HOST TEST: ok=%d stage=%s promptTokens=%d genTokens=%d ms=%lld truncated=%d\n",
           (int) r.ok, r.stage.c_str(), r.prompt_tokens, r.gen_tokens, r.ms, (int) r.truncated);
    printf("HOST TEST TEXT >>>%s<<<\n", r.text.c_str());
    if (!r.error.empty()) printf("HOST TEST ERROR: %s\n", r.error.c_str());

    llama_model_free(model);
    llama_backend_free();

    if (!r.ok || r.gen_tokens <= 0 || r.text.empty()) {
        fprintf(stderr, "HOST TEST FAIL: no tokens generated\n");
        return 1;
    }
    printf("HOST TEST PASS\n");
    return 0;
}
